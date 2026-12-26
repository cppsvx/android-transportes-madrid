package com.vxmad.transport.transit.kit.route

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class RouteContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    /** There is no feed of Metro yet (F10), so this is line 8 written by hand. */
    private val metroStops = listOf(
        "Nuevos Ministerios",
        "Colombia",
        "Pinar del Rey",
        "Mar de Cristal",
        "Feria de Madrid",
        "Aeropuerto T1-T2-T3",
        "Barajas",
        "Aeropuerto T4",
    )

    @Test
    fun `a metro line has its header, its hours and all its stops, which open`() {
        show(previewFound(previewLine("8", metroStops, TransportMode.METRO, colour = 0xF373B7)))

        compose.onNodeWithText("Línea 8").assertIsDisplayed()
        compose.onNodeWithText("Nuevos Ministerios – Aeropuerto T4").assertIsDisplayed()
        compose.onNodeWithText("Metro · Metro de Madrid").assertIsDisplayed()
        compose.onNodeWithText("Horario desde Nuevos Ministerios").assertIsDisplayed()
        compose.onNode(
            hasText("De lunes a viernes") and
                hasText("Primera salida 06:00, última 00:30 · cada 15 min a mediodía"),
        ).assertIsDisplayed()
        compose.onNode(hasText("Sábados") and hasText("Una sola salida, a las 09:00")).assertIsDisplayed()
        compose.onNode(hasText("Domingos") and hasText("Sin servicio")).assertIsDisplayed()
        scrollTo("8 paradas")
        metroStops.forEach(::scrollTo)

        scrollTo("Barajas")
        compose.onNodeWithText("Barajas").performClick()
        assertEquals(listOf("stop Barajas"), clicks)
    }

    @Test
    fun `the map opens in the chosen direction`() {
        show(previewFound(previewLine()))
        compose.onNodeWithText("Hacia Cercedilla").performClick()

        compose.onNodeWithContentDescription("Ver Línea C9 en el mapa").performClick()

        assertEquals(listOf("map 1"), clicks)
    }

    @Test
    fun `changing the direction turns the line round`() {
        show(previewFound(previewLine()))
        compose.onNodeWithText("Hacia Los Cotos").assertIsSelected()

        compose.onNodeWithText("Hacia Cercedilla").performClick()

        compose.onNodeWithText("Hacia Cercedilla").assertIsSelected()
        compose.onNodeWithText("Horario desde Los Cotos").assertIsDisplayed()
    }

    @Test
    fun `each stop opens its timetable in the chosen direction, but not the last one`() {
        show(previewFound(previewLine()))
        compose.onNodeWithText("Hacia Cercedilla").performClick()

        compose.onNodeWithContentDescription("Horario en Los Cotos").performClick()

        assertEquals(listOf("timetable 1 Los Cotos"), clicks)
        compose.onNodeWithContentDescription("Horario en Cercedilla").assertDoesNotExist()
    }

    @Test
    fun `each branch has its own stops`() {
        show(previewFound(previewBranchedLine()))
        compose.onNodeWithText("MONCLOA – COLONIA ESPAÑA").assertIsSelected()
        scrollTo("4 paradas")

        scrollTo("PºMORET – URB.EL GUIJO")
        compose.onNodeWithText("PºMORET – URB.EL GUIJO").performClick()

        scrollTo("3 paradas")
        compose.onNodeWithText("COLONIA ESPAÑA").assertDoesNotExist()
    }

    @Test
    fun `a branch with the same ends as another one says where it goes`() {
        fun branch(vararg names: String) = names.map { previewStop(TransportMode.INTERURBAN_BUS, it) }

        assertEquals(
            listOf("B", "X", null),
            branchesOf(listOf(branch("A", "B", "C"), branch("A", "X", "C"), branch("A", "D"))).map { it.via },
        )
    }

    @Test
    fun `a timetable out of date can be updated, and one that is missing can be downloaded`() {
        show(previewFound(previewLine(), isStale = true))

        compose.onNodeWithText("Actualizar el horario").performClick()

        assertEquals(listOf("timetable"), clicks)

        val status = FeedStatus(TransportMode.CERCANIAS, null, hasLastUpdateFailed = false, isStale = false)
        val missing = Cached(null, status)
        assertEquals(RouteUiState.NoTimetable(false), routeState(missing, RefreshState.IDLE))
        assertEquals(RouteUiState.NoTimetable(true), routeState(missing, RefreshState.RUNNING))
        val removed = Cached(null, status.copy(updatedAt = previewNow))
        assertEquals(RouteUiState.NotFound, routeState(removed, RefreshState.IDLE))
    }

    private fun scrollTo(text: String) {
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text))
    }

    private fun show(state: RouteUiState.Found) = compose.setContent {
        TransporteMadridTheme {
            RouteContent(
                mode = state.line.route.mode,
                state = state,
                actions = RouteActions(
                    onBack = { clicks += "back" },
                    onOpenStop = { clicks += "stop ${it.id}" },
                    onOpenTimetable = { clicks += "timetable ${it.directionId} ${it.stopId}" },
                    onUpdateTimetable = { clicks += "timetable" },
                    onShowOnMap = { clicks += "map $it" },
                ),
            )
        }
    }
}
