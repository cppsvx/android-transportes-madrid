package com.vxmad.transport.core.data.refresh

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.vxmad.transport.core.data.feed.FeedUpdater
import com.vxmad.transport.core.data.feed.TransitFeed
import com.vxmad.transport.core.data.feed.UnusableFeedException
import com.vxmad.transport.core.network.gtfs.GtfsException
import java.io.IOException

private const val TAG = "FeedRefresh"
private const val KEY_FEED = "feed"
private const val KEY_MAX_ATTEMPTS = "max_attempts"

/** Updates one feed. If it fails, the app keeps the data it has and [FeedUpdater] marks it as stale. */
internal class FeedRefreshWorker(context: Context, parameters: WorkerParameters, private val updater: FeedUpdater) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        // An old version of the app can have scheduled a feed that no longer exists.
        val feed = TransitFeed.entries.find { it.name == inputData.getString(KEY_FEED) } ?: return Result.failure()
        return try {
            updater.update(feed)
            Log.i(TAG, "$feed is up to date")
            Result.success()
        } catch (e: IOException) {
            Log.w(TAG, "Cannot update $feed, attempt ${runAttemptCount + 1}", e)
            if (canRetry(e)) Result.retry() else Result.failure()
        }
    }

    /**
     * A bad feed will not get better in some minutes, and downloading it again is expensive. After a
     * failure, periodic work waits for its next period.
     */
    private fun canRetry(error: IOException): Boolean {
        val isBadFeed = error is UnusableFeedException || error is GtfsException
        return !isBadFeed && runAttemptCount + 1 < inputData.getInt(KEY_MAX_ATTEMPTS, 1)
    }

    companion object {
        fun inputFor(feed: TransitFeed, maxAttempts: Int): Data =
            workDataOf(KEY_FEED to feed.name, KEY_MAX_ATTEMPTS to maxAttempts)
    }
}

/** Gives the workers of this module what they need. */
class FeedWorkerFactory(private val updater: FeedUpdater) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        FeedRefreshWorker::class.java.name -> FeedRefreshWorker(appContext, workerParameters, updater)
        else -> null
    }
}
