package com.vxmad.transport.core.data.refresh

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.feeds.TransitFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

/** After these attempts, about five hours, a periodic update waits for its next period. */
private const val PERIODIC_ATTEMPTS = 6

/** The wait before the second attempt. It doubles each time. */
private val firstBackoff = 10.minutes

enum class RefreshState {
    IDLE,

    /** The user asked for an update. There is no connection, or something stopped it and it starts again soon. */
    WAITING,
    RUNNING,
}

/** Decides when the feeds are updated. WorkManager remembers it when the app or the phone restarts. */
class FeedRefresher(private val context: Context) {
    /** Lazy because the application sets up WorkManager after creating the dependencies. */
    private val workManager by lazy { WorkManager.getInstance(context) }

    /**
     * Updates each feed periodically, from now on. The files are large, so it waits for a network
     * without data limits, unless the user [usesMobileData]. Calling it again keeps the times of the updates,
     * except for a feed with a new [TransitFeed.readerVersion], which starts again.
     */
    fun schedule(usesMobileData: Boolean) = schedule(usesMobileData, ExistingPeriodicWorkPolicy.UPDATE)

    /** Updates each feed as soon as the network allows it, and then periodically, as [schedule]. */
    fun restart(usesMobileData: Boolean) =
        schedule(usesMobileData, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)

    private fun schedule(usesMobileData: Boolean, policy: ExistingPeriodicWorkPolicy) =
        TransitFeed.entries.forEach { schedule(it, usesMobileData, policy) }

    private fun schedule(feed: TransitFeed, usesMobileData: Boolean, policy: ExistingPeriodicWorkPolicy) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (usesMobileData) NetworkType.CONNECTED else NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<FeedRefreshWorker>(feed.refreshInterval.toJavaDuration())
            .setInputData(FeedRefreshWorker.inputFor(feed, PERIODIC_ATTEMPTS))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, firstBackoff.toJavaDuration())
            .addTag(feed.name)
            .build()
        // Those of the previous versions of the app.
        for (version in 1 until feed.readerVersion) workManager.cancelUniqueWork(feed.periodicWork(version))
        workManager.enqueueUniquePeriodicWork(feed.periodicWork(), policy, request)
    }

    /** Updates a mode because the user asks for it, so any network is good. It tries only once. */
    fun refreshNow(mode: TransportMode) {
        val feed = feedOf(mode)
        val request = OneTimeWorkRequestBuilder<FeedRefreshWorker>()
            .setInputData(FeedRefreshWorker.inputFor(feed, maxAttempts = 1))
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            // If the app is closed in the middle, the user is waiting: the least time that Android lets.
            .setBackoffCriteria(BackoffPolicy.LINEAR, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .addTag(feed.name)
            .build()
        workManager.enqueueUniqueWork(feed.manualWork, ExistingWorkPolicy.REPLACE, request)
    }

    fun state(mode: TransportMode): Flow<RefreshState> =
        flow { emitAll(workManager.getWorkInfosByTagFlow(feedOf(mode).name)) }.map(::stateOf).distinctUntilChanged()

    private fun stateOf(works: List<WorkInfo>): RefreshState = when {
        works.any { it.state == WorkInfo.State.RUNNING } -> RefreshState.RUNNING

        // The periodic work is always waiting for its next time.
        works.any { it.periodicityInfo == null && !it.state.isFinished } -> RefreshState.WAITING

        else -> RefreshState.IDLE
    }

    private fun feedOf(mode: TransportMode) = TransitFeed.entries.first { it.mode == mode }
}

/** Each version of the reader has its own work, so a new one runs as soon as possible. The first has no number. */
internal fun TransitFeed.periodicWork(version: Int = readerVersion) =
    if (version == 1) "refresh-$name" else "refresh-$name-$version"

internal val TransitFeed.manualWork get() = "refresh-now-$name"
