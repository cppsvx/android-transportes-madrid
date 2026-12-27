package com.vxmad.transport.core.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryTest {
    private val repository = newRepository()

    @Test
    fun `a new user has the default settings`() = runBlocking {
        assertEquals(Settings(), repository.settings.first())
    }

    @Test
    fun `the introduction stays done after the app restarts`() = runBlocking {
        repository.finishOnboarding()

        assertTrue(newRepository().settings.first().isOnboardingDone)
    }

    private fun newRepository() =
        SettingsRepository(ApplicationProvider.getApplicationContext<Context>(), Dispatchers.IO)
}
