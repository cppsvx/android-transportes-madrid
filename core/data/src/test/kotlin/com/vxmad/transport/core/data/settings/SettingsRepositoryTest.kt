package com.vxmad.transport.core.data.settings

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.CercaniasArea
import com.vxmad.transport.core.common.TransportMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun `the choices are saved, and each change keeps the others`() = runBlocking {
        repository.update { it.copy(theme = ThemeChoice.DARK, usesMobileData = true) }
        repository.update { it.copy(defaultMode = TransportMode.EMT_BUS) }
        val expected = Settings(theme = ThemeChoice.DARK, defaultMode = TransportMode.EMT_BUS, usesMobileData = true)
        assertEquals(expected, newRepository().settings.first())

        repository.update { it.copy(defaultMode = null) }
        assertEquals(expected.copy(defaultMode = null), newRepository().settings.first())
    }

    @Test
    fun `the city of the alerts is saved, and also that there is none`() = runBlocking {
        repository.update { it.copy(alertsCity = CercaniasArea.MALAGA) }
        assertEquals(CercaniasArea.MALAGA, newRepository().settings.first().alertsCity)

        repository.update { it.copy(alertsCity = null) }
        assertNull(newRepository().settings.first().alertsCity)
    }

    @Test
    fun `a choice that no longer exists is the default one`() = runBlocking {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit(commit = true) {
                putString("theme", "SEPIA").putString("default_mode", "TRAM").putString("alerts_city", "ATLANTIS")
            }

        assertEquals(Settings(), newRepository().settings.first())
    }

    private fun newRepository() =
        SettingsRepository(ApplicationProvider.getApplicationContext<Context>(), Dispatchers.IO)
}
