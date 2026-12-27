package com.vxmad.transport.feature.widgets.refresh

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

internal const val PERIODIC_WORK = "refresh-widgets"
internal const val MANUAL_WORK = "refresh-widgets-now"

/** The shortest that WorkManager allows. */
internal val widgetRefreshInterval = 15.minutes

/** Decides when the widgets are refreshed. Without widgets, nothing runs. */
internal class WidgetRefresher(private val context: Context) {
    /** Lazy because the application sets up WorkManager after creating the dependencies. */
    private val workManager by lazy { WorkManager.getInstance(context) }

    /** Refreshes the widgets now, and then periodically. Without a connection they show the timetable. */
    fun start() {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(widgetRefreshInterval.toJavaDuration())
            // refreshNow does the first one.
            .setInitialDelay(widgetRefreshInterval.toJavaDuration())
            .setConstraints(Constraints(requiresBatteryNotLow = true))
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        refreshNow()
    }

    fun refreshNow() {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build()
        workManager.enqueueUniqueWork(MANUAL_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun stop() {
        workManager.cancelUniqueWork(PERIODIC_WORK)
        workManager.cancelUniqueWork(MANUAL_WORK)
    }
}
