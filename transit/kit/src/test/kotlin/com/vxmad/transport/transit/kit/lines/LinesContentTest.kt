package com.vxmad.transport.transit.kit.lines

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.previewRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class LinesContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()
    private val status = FeedStatus(
        mode = TransportMode.METRO,
        updatedAt = previewNow,
        hasLastUpdateFailed = false,
        isStale = false,
        hasTimetable = false,
    )
    private val lines = listOf(
        previewRoute("1", null, TransportMode.METRO).copy(longName = "Pinar de Chamartin - Valdecarros"),
        previewRoute("6", null, TransportMode.METRO).copy(longName = "Circular"),
        previewRoute("R", null, TransportMode.METRO),
    )

    @Test
    fun `each line has its sign and its ends, and opens`() {
        show(LinesUiState.Found(lines, status, RefreshState.IDLE))

        compose.onNodeWithText("La app no tiene horarios de Metro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Powered by CRTM", substring = true).assertIsDisplayed()
        compose.onNode(hasText("Línea R") and hasClickAction()).assertIsDisplayed()
        compose.onNode(hasContentDescription("Línea 1") and hasText("Pinar de Chamartin - Valdecarros"))
            .performClick()
        assertEquals(listOf("line 1"), clicks)
    }

    @Test
    fun `the search is for the stations of the mode`() {
        show(LinesUiState.Found(lines, status, RefreshState.IDLE))

        compose.onNodeWithContentDescription("Buscar en Metro").performClick()

        assertEquals(listOf("search"), clicks)
    }

    @Test
    fun `without lines it offers to download them`() {
        show(LinesUiState.NoLines(RefreshState.IDLE))

        compose.onNodeWithText("Reintentar").performClick()

        assertEquals(listOf("update"), clicks)
    }

    @Test
    fun `the routes of the same line are one row`() {
        val routes = listOf(lines[0], lines[1], lines[1].copy(id = "other"))

        assertEquals(
            LinesUiState.Found(lines.take(2), status, RefreshState.IDLE),
            linesState(Cached(routes, status), RefreshState.IDLE),
        )
        RefreshState.entries.forEach {
            assertEquals(LinesUiState.NoLines(it), linesState(Cached(emptyList(), status), it))
        }
    }

    @Test
    fun `the lines of Cercanías are in order, without the name of only one way`() {
        val routes = listOf("C10" to "Villalba - T4", "C2" to "Atocha - Parla", "C2" to "Parla - Atocha")
            .mapIndexed { id, (name, way) -> previewRoute(name, null).copy(id = "$id", longName = way) }

        val lines = (linesState(Cached(routes, status), RefreshState.IDLE) as LinesUiState.Found).lines

        assertEquals(listOf("C2" to null, "C10" to "Villalba - T4"), lines.map { it.shortName to it.longName })
    }

    @Test
    fun `the C1 of each city is another line, under the name of its city`() {
        val routes = listOf("32T1C1", "10T1C1", "10T2C1").map { previewRoute("C1", null).copy(id = it) }

        val state = linesState(Cached(routes, status), RefreshState.IDLE)
        show(state)

        assertEquals(listOf("10T1C1", "32T1C1"), (state as LinesUiState.Found).lines.map { it.id })
        compose.onNodeWithText("Madrid").assertIsDisplayed()
        compose.onNodeWithText("Málaga").assertIsDisplayed()
    }

    @Test
    fun `the lines of the interurban buses are in the order of their numbers`() {
        val routes = listOf("421", "N401", "312A", "FS2", "312", "151")
            .map { previewRoute(it, colour = null, TransportMode.INTERURBAN_BUS) }

        val lines = (linesState(Cached(routes, status), RefreshState.IDLE) as LinesUiState.Found).lines

        assertEquals(listOf("151", "312", "312A", "421", "FS2", "N401"), lines.map { it.shortName })
    }

    private fun show(state: LinesUiState) = compose.setContent {
        TransporteMadridTheme {
            LinesContent(
                mode = TransportMode.METRO,
                state = state,
                actions = LinesActions(
                    onBack = { clicks += "back" },
                    onSearch = { clicks += "search" },
                    onOpenLine = { clicks += "line ${it.id}" },
                    onUpdate = { clicks += "update" },
                ),
            )
        }
    }
}
