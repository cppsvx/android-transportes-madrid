package com.vxmad.transport.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.ModeUiState
import com.vxmad.transport.Preload
import com.vxmad.transport.PreloadStep
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.preloadOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es")
class PreloadTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val downloaded = mode(updatedAt = Instant.parse("2026-12-28T10:00:00Z"))
    private val missing = mode(updatedAt = null)

    @Test
    fun `with all the data there is nothing to say, not even if an update fails`() {
        assertNull(preloadOf(listOf(downloaded, downloaded.copy(refresh = RefreshState.RUNNING))))
        assertNull(preloadOf(listOf(mode(Instant.parse("2026-12-28T10:00:00Z"), hasFailed = true))))
    }

    @Test
    fun `it says nothing until the state of every mode is known`() {
        assertNull(preloadOf(listOf(missing, ModeUiState(TransportMode.METRO))))
    }

    @Test
    fun `it counts the modes that are downloaded`() {
        assertEquals(Preload(2, 3, PreloadStep.NEEDS_WIFI), preloadOf(listOf(downloaded, missing, downloaded)))
    }

    @Test
    fun `a download that runs is more important than one that failed`() {
        val failed = mode(updatedAt = null, hasFailed = true)

        assertEquals(PreloadStep.FAILED, stepOf(missing, failed))
        assertEquals(PreloadStep.WAITING, stepOf(failed, missing.copy(refresh = RefreshState.WAITING)))
        assertEquals(PreloadStep.RUNNING, stepOf(failed, missing.copy(refresh = RefreshState.RUNNING)))
    }

    @Test
    fun `the update of a mode with data is not part of it`() {
        assertEquals(PreloadStep.NEEDS_WIFI, stepOf(missing, downloaded.copy(refresh = RefreshState.RUNNING)))
    }

    @Test
    fun `with the setting of mobile data it does not ask for Wi-Fi`() {
        assertEquals(PreloadStep.NEEDS_NETWORK, stepOf(missing.copy(usesMobileData = true)))
    }

    @Test
    fun `the card has the progress, and the button to download now`() {
        var downloads = 0
        compose.setContent { PreloadCard(Preload(1, 4, PreloadStep.NEEDS_WIFI), onDownload = { downloads++ }) }

        compose.onNodeWithText("1 de 4 transportes descargados", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Descargar ahora").performClick()

        assertEquals(1, downloads)
    }

    @Test
    fun `while it downloads there is no button`() {
        compose.setContent { PreloadCard(Preload(1, 4, PreloadStep.RUNNING), onDownload = {}) }

        compose.onNodeWithText("Descargando… Puedes usar la app mientras tanto.").assertIsDisplayed()
        compose.onNode(hasClickAction()).assertDoesNotExist()
    }

    private fun stepOf(vararg modes: ModeUiState) = preloadOf(modes.toList())?.step

    private fun mode(updatedAt: Instant?, hasFailed: Boolean = false) = ModeUiState(
        mode = TransportMode.METRO,
        status = FeedStatus(TransportMode.METRO, updatedAt, hasFailed, isStale = hasFailed, hasTimetable = true),
        refresh = RefreshState.IDLE,
    )
}
