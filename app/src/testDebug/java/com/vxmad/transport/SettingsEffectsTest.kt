package com.vxmad.transport

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SettingsEffectsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = SettingsRepository(context, Dispatchers.IO)
    private val scope = CoroutineScope(Dispatchers.Default)

    @After
    fun stop() = scope.cancel()

    @Test
    fun `the timetables are downloaded after the introduction, and not before`() {
        WorkManager.initialize(context, Configuration.Builder().build())
        SettingsEffects(context, repository, FeedRefresher(context), scope).start()
        assertFalse(isScheduledWithin(millis = 500))

        runBlocking { repository.finishOnboarding() }

        assertTrue(isScheduledWithin(millis = 10_000))
    }

    /** Android tells about a change of the settings on the main thread, which is the one of the test. */
    private fun isScheduledWithin(millis: Long): Boolean {
        val end = System.nanoTime() + millis * 1_000_000
        while (System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            val works = WorkManager.getInstance(context).getWorkInfosByTag(TransportMode.EMT_BUS.name).get()
            if (works.isNotEmpty()) return true
            Thread.sleep(20)
        }
        return false
    }
}
