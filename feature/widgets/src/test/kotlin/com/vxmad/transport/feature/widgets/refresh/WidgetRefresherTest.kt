package com.vxmad.transport.feature.widgets.refresh

import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetRefresherTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val workManager by lazy { WorkManager.getInstance(context) }
    private val refresher = WidgetRefresher(context)

    @Before
    fun startWorkManager() {
        // The works stay in the queue: what they do is not what is tested here.
        val configuration = Configuration.Builder().setMinimumLoggingLevel(Log.ERROR).setExecutor {}.build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
    }

    @Test
    fun `the widgets are refreshed every 15 minutes, also without a connection`() {
        refresher.start()

        val work = periodicWork().single()
        assertEquals(widgetRefreshInterval.inWholeMilliseconds, work.periodicityInfo?.repeatIntervalMillis)
        assertEquals(NetworkType.NOT_REQUIRED, work.constraints.requiredNetworkType)
        assertTrue(work.constraints.requiresBatteryNotLow())
        assertEquals(1, workManager.getWorkInfosForUniqueWork(MANUAL_WORK).get().size)
    }

    @Test
    fun `another widget does not change the schedule`() {
        refresher.start()
        val before = periodicWork().single()

        refresher.start()

        assertEquals(before.id, periodicWork().single().id)
        assertEquals(before.nextScheduleTimeMillis, periodicWork().single().nextScheduleTimeMillis)
    }

    @Test
    fun `without widgets nothing runs`() {
        refresher.start()

        refresher.stop()

        assertEquals(listOf(WorkInfo.State.CANCELLED), periodicWork().map { it.state })
    }

    private fun periodicWork() = workManager.getWorkInfosForUniqueWork(PERIODIC_WORK).get()
}
