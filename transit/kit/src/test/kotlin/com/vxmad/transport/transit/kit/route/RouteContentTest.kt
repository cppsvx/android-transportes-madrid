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
class RouteContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    private val trainStops = listOf(
        "Príncipe Pío",
        "Pirámides",
        "Delicias",
        "Méndez Álvaro",
        "Atocha",
        "Recoletos",
        "Chamartín",
        "Aeropuerto T4",
    )

    @Test
    fun `a line has its header, its hours and all its stops, which open`() {
        show(previewFound(previewLine("C10", trainStops)))

        compose.onNodeWithText("Línea C10").assertIsDisplayed()
        compose.onNodeWithText("Príncipe Pío – Aeropuerto T4").assertIsDisplayed()
        compose.onNodeWithText("Cercanías · Renfe").assertIsDisplayed()
        compose.onNodeWithText("Horario desde Príncipe Pío").assertIsDisplayed()
        compose.onNode(
            hasText("De lunes a viernes") and
                hasText("Primera salida 06:00, última 00:30 · cada 15 min a mediodía"),
        ).assertIsDisplayed()
        compose.onNode(hasText("Sábados") and hasText("Una sola salida, a las 09:00")).assertIsDisplayed()
        compose.onNode(hasText("Domingos") and hasText("Sin servicio")).assertIsDisplayed()
        scrollTo("8 paradas")
        trainStops.forEach(::scrollTo)

        scrollTo("Recoletos")
        compose.onNodeWithText("Recoletos").performClick()
        assertEquals(listOf("stop Recoletos"), clicks)
    }

    @Test
    fun `a night line says it`() {
        val line = previewLine("N1", listOf("Cibeles", "Sanchinarro"), TransportMode.EMT_BUS, colour = 0x000000)
        show(previewFound(line.copy(route = line.route.copy(isNight = true))))

        compose.onNodeWithText("Línea nocturna · EMT de Madrid").assertIsDisplayed()
        compose.onNodeWithText("Las horas después de medianoche son ya del día siguiente").assertIsDisplayed()
        compose.onNodeWithContentDescription("Línea N1, nocturna", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `a line without a timetable says so, and has no hours`() {
        val stops = listOf("Laguna", "Carpetana", "Lucero", "Laguna")
        show(previewFound(previewLine("6", stops, TransportMode.METRO, colour = null), isStale = true))

        compose.onNodeWithText("La app no tiene horarios de Metro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Datos actualizados", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Horario desde", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Horario en Carpetana").assertDoesNotExist()
        compose.onNodeWithText("Actualizar los datos").performClick()
        assertEquals(listOf("timetable"), clicks)
        // It is circular, so both directions end at Laguna.
        compose.onNodeWithText("Hacia Carpetana").assertIsSelected()
        compose.onNodeWithText("Hacia Lucero").assertIsDisplayed()
    }

    @Test
    fun `a line without trips says that nobody publishes them`() {
        val route = previewRoute("223", colour = null, TransportMode.INTERURBAN_BUS)
            .copy(longName = "MADRID (Avda. América)-ALCALÁ DE HENARES")
        show(previewFound(LineUi(route, directions = emptyList())))

        compose.onNodeWithText("Línea 223").assertIsDisplayed()
        compose.onNodeWithText("MADRID (Avda. América)-ALCALÁ DE HENARES").assertIsDisplayed()
        compose.onNodeWithText("El operador no publica", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("en el mapa", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the map opens in the chosen direction`() {
        show(previewFound(previewLine()))
        compose.onNodeWithText("Hacia Cercedilla").performClick()

        compose.onNodeWithContentDescription("Ver Línea C9 en el mapa").performClick()

        assertEquals(listOf("map 1"), clicks)
    }

    @Test
    fun `the fares open from a line`() {
        show(previewFound(previewLine()))

        compose.onNodeWithText("¿Cuánto cuesta el viaje?").performClick()

        assertEquals(listOf("fares"), clicks)
    }

    @Test
    fun `a line of another network has no fares, because those of the app are of Madrid`() {
        val line = previewLine()
        show(previewFound(line.copy(route = line.route.copy(id = "40T0002C9"))))

        compose.onNodeWithText("Línea C9").assertIsDisplayed()
        compose.onNodeWithText("¿Cuánto cuesta el viaje?").assertDoesNotExist()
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
    fun `branches never have the same name, although no stop is only of one of them`() {
        fun branch(vararg names: String) = names.map { previewStop(TransportMode.INTERURBAN_BUS, it) }

        val branches = branchesOf(
            listOf(
                branch("A", "M", "Z"),
                branch("A", "N", "X", "Z"),
                branch("A", "N", "Y", "Z"),
                branch("A", "X", "Y", "Z"),
            ),
        )

        assertEquals(listOf("M", "N", "Y", "X"), branches.map { it.via })
    }

    @Test
    fun `branches that only change of bay in an interchange say the number of the stop`() {
        val bays = listOf("17472", "18074").map { code ->
            listOf(
                previewStop(TransportMode.INTERURBAN_BUS, "PLAZA CASTILLA", code),
                previewStop(TransportMode.INTERURBAN_BUS, "BEGONIA"),
            )
        }
        val line = previewBranchedLine()
        val direction = line.directions.single().copy(branches = branchesOf(bays))
        show(previewFound(line.copy(directions = listOf(direction))))

        scrollTo("PLAZA CASTILLA – BEGONIA · Parada 17472")
        scrollTo("PLAZA CASTILLA – BEGONIA · Parada 18074")
    }

    @Test
    fun `two directions with the same destination say where they start`() {
        val mode = TransportMode.INTERURBAN_BUS
        val directions = listOf(
            previewDirection(0, listOf(listOf("HIEDRA", "BAUNATAL", "CHAMARTÍN")), mode),
            previewDirection(1, listOf(listOf("BAUNATAL", "CHAMARTÍN")), mode),
        )
        show(previewFound(LineUi(previewRoute("154", colour = null, mode), directions)))
        compose.onNodeWithText("Hacia CHAMARTÍN desde HIEDRA").assertIsSelected()

        compose.onNodeWithText("Hacia CHAMARTÍN desde BAUNATAL").performClick()

        compose.onNodeWithText("Horario desde BAUNATAL").assertIsDisplayed()
    }

    @Test
    fun `a timetable out of date can be updated, and one that is missing can be downloaded`() {
        show(previewFound(previewLine(), isStale = true))

        compose.onNodeWithText("Actualizar el horario").performClick()

        assertEquals(listOf("timetable"), clicks)

        val status = FeedStatus(TransportMode.CERCANIAS, null, hasLastUpdateFailed = false, isStale = false)
        val missing = Cached(null, status)
        RefreshState.entries.forEach { assertEquals(RouteUiState.NoTimetable(it), routeState(missing, it)) }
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
                    onOpenFares = { clicks += "fares" },
                ),
            )
        }
    }
}
