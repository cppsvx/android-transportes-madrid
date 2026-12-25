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
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.feed.TransitFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

/** After these attempts, about five hours, a periodic update waits for its next period. */
private const val PERIODIC_ATTEMPTS = 6

/** The wait before the second attempt. It doubles each time. */
private val firstBackoff = 10.minutes

enum class RefreshState {
    /** The operator publishes no timetable. */
    UNAVAILABLE,
    IDLE,

    /** The user asked for an update, and there is no connection. */
    WAITING,
    RUNNING,
}

/** Decides when the feeds are updated. WorkManager remembers it when the app or the phone restarts. */
class FeedRefresher(private val context: Context) {
    /** Lazy because the application sets up WorkManager after creating the dependencies. */
    private val workManager by lazy { WorkManager.getInstance(context) }

    /**
     * Updates each feed periodically, from now on. The files are large, so it waits for a network
     * without data limits. Calling it again changes nothing, unless the intervals have changed.
     */
    fun schedule() = TransitFeed.entries.forEach { feed ->
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<FeedRefreshWorker>(feed.refreshInterval.toJavaDuration())
            .setInputData(FeedRefreshWorker.inputFor(feed, PERIODIC_ATTEMPTS))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, firstBackoff.toJavaDuration())
            .addTag(feed.name)
            .build()
        workManager.enqueueUniquePeriodicWork(feed.periodicWork, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Updates a mode because the user asks for it, so any network is good. It tries only once. */
    fun refreshNow(mode: TransportMode) {
        val feed = feedOf(mode) ?: return
        val request = OneTimeWorkRequestBuilder<FeedRefreshWorker>()
            .setInputData(FeedRefreshWorker.inputFor(feed, maxAttempts = 1))
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .addTag(feed.name)
            .build()
        workManager.enqueueUniqueWork(feed.manualWork, ExistingWorkPolicy.REPLACE, request)
    }

    fun state(mode: TransportMode): Flow<RefreshState> {
        val feed = feedOf(mode) ?: return flowOf(RefreshState.UNAVAILABLE)
        return flow { emitAll(workManager.getWorkInfosByTagFlow(feed.name)) }.map(::stateOf).distinctUntilChanged()
    }

    private fun stateOf(works: List<WorkInfo>): RefreshState = when {
        works.any { it.state == WorkInfo.State.RUNNING } -> RefreshState.RUNNING

        // The periodic work is always waiting for its next time.
        works.any { it.periodicityInfo == null && !it.state.isFinished } -> RefreshState.WAITING

        else -> RefreshState.IDLE
    }

    private fun feedOf(mode: TransportMode) = TransitFeed.entries.find { it.mode == mode }
}

internal val TransitFeed.periodicWork get() = "refresh-$name"

internal val TransitFeed.manualWork get() = "refresh-now-$name"
