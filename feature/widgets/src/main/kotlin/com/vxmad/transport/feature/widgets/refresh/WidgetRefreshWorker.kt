package com.vxmad.transport.feature.widgets.refresh

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/** Refreshes all the widgets, of any mode. */
internal class WidgetRefreshWorker(
    context: Context,
    parameters: WorkerParameters,
    private val updater: WidgetUpdater,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        updater.updateAll()
        return Result.success()
    }
}

/** Gives the workers of this module what they need. */
class WidgetWorkerFactory internal constructor(private val updater: WidgetUpdater) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        WidgetRefreshWorker::class.java.name -> WidgetRefreshWorker(appContext, workerParameters, updater)
        else -> null
    }
}
