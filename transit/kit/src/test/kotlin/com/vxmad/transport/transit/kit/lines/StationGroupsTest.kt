package com.vxmad.transport.transit.kit.lines

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class StationGroupsTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()
    private var isShown by mutableStateOf(false)
    private var openLines by mutableStateOf(emptyList<String>())

    @Test
    fun `a station is under every line that serves it, by any of its routes`() {
        val atocha = previewStop(TransportMode.CERCANIAS, "Atocha").copy(id = "18000")
        val parla = previewStop(TransportMode.CERCANIAS, "Parla").copy(id = "37012")
        val routes = listOf("C10" to "a", "C4" to "b", "C4" to "c", "C9" to "d")
            .map { (name, id) -> previewRoute(name, colour = null).copy(id = id) }

        val groups = stationsByLine(
            routes = routes,
            stations = listOf(atocha, parla),
            stopsOfRoutes = mapOf("a" to setOf("18000"), "b" to setOf("37012"), "c" to setOf("18000")),
        )

        assertEquals(
            listOf("C4" to listOf(atocha, parla), "C10" to listOf(atocha)),
            groups.map { it.line.shortName to it.stations },
        )
    }

    @Test
    fun `the lines of two cities with the same name do not share their stations`() {
        val sol = previewStop(TransportMode.CERCANIAS, "Sol").copy(id = "18101")
        val fuengirola = previewStop(TransportMode.CERCANIAS, "Fuengirola").copy(id = "54516")
        val routes = listOf("10T1C1", "32T1C1").map { previewRoute("C1", colour = null).copy(id = it) }

        val groups = stationsByLine(
            routes = routes,
            stations = listOf(sol, fuengirola),
            stopsOfRoutes = mapOf("10T1C1" to setOf("18101"), "32T1C1" to setOf("54516")),
        )

        assertEquals(listOf(listOf(sol), listOf(fuengirola)), groups.map { it.stations })
    }

    @Test
    fun `each line opens and closes, and its stations open`() {
        show()
        compose.onNodeWithText("Estaciones").performClick()
        compose.onAllNodesWithText(ATOCHA).assertCountEquals(0)

        compose.onNodeWithText("Línea C3").performClick()
        compose.onNodeWithText("Línea C5").performClick()
        compose.onAllNodesWithText(ATOCHA).assertCountEquals(2)
        compose.onNodeWithText("Aranjuez").performClick()
        assertEquals(1, clicks.size)

        compose.onNodeWithText("Línea C3").performClick()
        compose.onAllNodesWithText(ATOCHA).assertCountEquals(1)
    }

    @Test
    fun `the feed has no fare zones, so they are not mentioned`() {
        isShown = true
        openLines = listOf("C3", "C5")
        show()

        compose.onAllNodesWithText("zona", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    private fun show() = compose.setContent {
        val status = FeedStatus(TransportMode.CERCANIAS, previewNow, hasLastUpdateFailed = false, isStale = false)
        val groups = previewLineStations()
        TransporteMadridTheme {
            LinesContent(
                mode = TransportMode.CERCANIAS,
                state = LinesUiState.Found(groups.map { it.line }, status, RefreshState.IDLE),
                actions = LinesActions({}, {}, {}, {}),
                stations = StationsList(
                    isShown = isShown,
                    groups = groups,
                    openLines = openLines,
                    onShow = { isShown = it },
                    onToggleLine = { openLines = if (it in openLines) openLines - it else openLines + it },
                    onOpenStop = { clicks += it.id },
                ),
            )
        }
    }

    private companion object {
        const val ATOCHA = "Madrid-Atocha Cercanías"
    }
}
