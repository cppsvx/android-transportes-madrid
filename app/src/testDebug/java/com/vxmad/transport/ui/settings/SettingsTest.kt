package com.vxmad.transport.ui.settings

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.CacheCleaner
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.core.data.settings.ThemeChoice
import com.vxmad.transport.transit.kit.AppTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class SettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val repository = SettingsRepository(ApplicationProvider.getApplicationContext<Context>(), Dispatchers.IO)
    private var clearMap: suspend () -> Unit = {}
    private val events = mutableListOf<String>()
    private var background = Color.Unspecified

    @Test
    fun `the theme changes at once, and is saved`() {
        start()
        assertTrue(background.luminance() > 0.5f)

        choose("Oscuro")
        waitUntil { background.luminance() < 0.5f }
        compose.onNodeWithText("Oscuro").assertIsSelected()
        assertEquals(ThemeChoice.DARK, saved().theme)

        choose("Claro")
        waitUntil { background.luminance() > 0.5f }
    }

    @Test
    fun `the preferred transport and the network are saved`() {
        start()

        choose("Metro")
        waitUntil { saved().defaultMode == TransportMode.METRO }
        choose("Descargar horarios con datos móviles")
        waitUntil { saved().usesMobileData }
        compose.onNodeWithText("Descargar horarios con datos móviles").assertIsOn()

        choose("Ninguno")
        waitUntil { saved().defaultMode == null }
    }

    @Test
    fun `the data is deleted only if the user confirms it, and then it is downloaded again`() {
        val map = CompletableDeferred<Unit>()
        clearMap = { map.await() }
        start()

        choose("Borrar los datos descargados")
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(emptyList<String>(), events)

        choose("Borrar los datos descargados")
        compose.onNodeWithText("Borrar").performClick()
        waitFor("Borrando…")
        map.complete(Unit)
        waitFor("Datos borrados. Los horarios se descargarán de nuevo.")
        assertEquals(listOf("clear", "download"), events)
    }

    @Test
    fun `if a part cannot be deleted, it says so, and the timetables are downloaded anyway`() {
        clearMap = { throw IOException("Full") }
        start()

        choose("Borrar los datos descargados")
        compose.onNodeWithText("Borrar").performClick()

        waitFor("No se han podido borrar todos los datos")
        assertEquals(listOf("clear", "download"), events)
    }

    private fun start() {
        val cleaner = CacheCleaner(
            parts = listOf({ clearMap() }, { events += "clear" }),
            downloadAgain = { events += "download" },
            scope = CoroutineScope(Dispatchers.Default),
        )
        val viewModel = SettingsViewModel(repository, cleaner)
        compose.setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            AppTheme(settings?.theme ?: ThemeChoice.SYSTEM) {
                background = MaterialTheme.colorScheme.background
                SettingsScreen(onBack = {}, onOpenLicences = {}, viewModel = viewModel)
            }
        }
        waitFor("Tema")
    }

    private fun choose(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    /** Android tells about a change of the settings on the main thread, which only runs when the test lets it. */
    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(timeoutMillis = 5_000) {
        compose.waitForIdle()
        condition()
    }

    private fun waitFor(text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun saved(): Settings = runBlocking { repository.settings.first() }
}
