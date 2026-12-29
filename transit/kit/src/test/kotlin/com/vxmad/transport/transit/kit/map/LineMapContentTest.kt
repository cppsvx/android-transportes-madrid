package com.vxmad.transport.transit.kit.map

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewNow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The map itself needs a device: here a text takes its place. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class LineMapContentTest {
    @get:Rule
    val compose = createComposeRule()

    private var directionId by mutableIntStateOf(1)
    private val clicks = mutableListOf<String>()

    @Test
    fun `it opens in the given direction, and lets change it`() {
        show(previewLineMap())

        compose.onNodeWithText("Línea 27").assertIsDisplayed()
        compose.onNodeWithText("Hacia Embajadores").assertIsSelected()
        compose.onNodeWithText("map of 1").assertIsDisplayed()
        compose.onNodeWithText("EMT de Madrid", substring = true).assertDoesNotExist()
        compose.onNodeWithText("no publica todo el recorrido", substring = true).assertDoesNotExist()

        compose.onNodeWithText("Hacia Plaza Castilla").performClick()

        compose.onNodeWithText("Hacia Plaza Castilla").assertIsSelected()
        compose.onNodeWithText("map of 0").assertIsDisplayed()
    }

    @Test
    fun `a direction says where it starts if the other one has the same destination`() {
        val line = previewLineMap()
        val directions = line.directions.map { it.copy(destination = "Chamartín", origin = "Start ${it.id}") }
        show(line.copy(directions = directions))

        compose.onNodeWithText("Hacia Chamartín desde Start 1").assertIsSelected()
        compose.onNodeWithText("Hacia Chamartín desde Start 0").assertIsDisplayed()
    }

    @Test
    fun `a direction that is not in the timetable any more gives the first one`() {
        directionId = 7
        show(previewLineMap())

        compose.onNodeWithText("map of 0").assertIsDisplayed()
    }

    @Test
    fun `it says when a path is missing, and the stops are still there`() {
        show(previewLineMap(isComplete = false))

        compose.onNodeWithText("no publica todo el recorrido", substring = true).assertIsDisplayed()
        compose.onNodeWithText("map of 1").assertIsDisplayed()
    }

    @Test
    fun `without a timetable there is a way out`() {
        show(LineMapUiState.NoTimetable(RefreshState.IDLE))

        compose.onNodeWithText("Reintentar").performClick()

        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `a line that is missing was not downloaded, or was removed`() {
        val status = FeedStatus(TransportMode.EMT_BUS, null, hasLastUpdateFailed = false, isStale = false)
        val missing = Cached(null, status)
        RefreshState.entries.forEach { assertEquals(LineMapUiState.NoTimetable(it), lineMapState(missing, it)) }
        val removed = Cached(null, status.copy(updatedAt = previewNow))
        assertEquals(LineMapUiState.NotFound, lineMapState(removed, RefreshState.IDLE))
    }

    private fun show(state: LineMapUiState) = compose.setContent {
        TransporteMadridTheme {
            LineMapContent(
                mode = TransportMode.EMT_BUS,
                state = state,
                directionId = directionId,
                onSelectDirection = { directionId = it },
                onDownload = { clicks += "download" },
                onBack = {},
            ) { _, direction -> Text("map of ${direction.id}") }
        }
    }
}
