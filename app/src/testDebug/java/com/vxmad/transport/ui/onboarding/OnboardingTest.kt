package com.vxmad.transport.ui.onboarding

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.MainViewModel
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.ui.AppStart
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class OnboardingTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** Another one is another start of the app. */
    private var viewModel by mutableStateOf(newViewModel())

    @Test
    fun `it explains the app, the data, the location and the notifications, and then opens the app`() {
        start()

        listOf("Todo el transporte de Madrid", "De dónde salen los datos", "Tu ubicación").forEach { title ->
            waitFor(title)
            compose.onNodeWithText("Siguiente").performClick()
        }
        waitFor("Sin notificaciones")
        compose.onNodeWithText("Saltar").assertDoesNotExist()
        compose.onNodeWithText("Empezar").performClick()

        waitFor("App")
    }

    @Test
    fun `it can be skipped, and it is not shown again`() {
        start()
        waitFor("Saltar")
        compose.onNodeWithText("Saltar").performClick()
        waitFor("App")

        viewModel = newViewModel()

        waitFor("App")
        compose.onNodeWithText("Saltar").assertDoesNotExist()
    }

    @Test
    fun `the page of the data credits every source`() {
        start()
        waitFor("Siguiente")
        compose.onNodeWithText("Siguiente").performClick()

        listOf("Renfe Operadora", "CRTM", "Bibo", "Ayuntamiento de Madrid", "Open-Meteo", "OpenStreetMap").forEach {
            compose.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `back returns to the page before`() {
        start()
        waitFor("Siguiente")
        compose.onNodeWithText("Siguiente").performClick()
        waitFor("2 de 4")

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        waitFor("1 de 4")
    }

    private fun start() = compose.setContent {
        TransporteMadridTheme {
            key(viewModel) {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                AppStart(settings, onFinishOnboarding = viewModel::finishOnboarding) { Text("App") }
            }
        }
    }

    private fun waitFor(text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun newViewModel() =
        MainViewModel(SettingsRepository(ApplicationProvider.getApplicationContext<Context>(), Dispatchers.IO))
}
