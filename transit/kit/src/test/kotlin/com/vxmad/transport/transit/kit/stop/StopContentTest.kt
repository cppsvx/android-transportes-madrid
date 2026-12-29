package com.vxmad.transport.transit.kit.stop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.contentColourOn
import com.vxmad.transport.transit.kit.departures.DeparturesUiState
import com.vxmad.transport.transit.kit.departures.previewDeparture
import com.vxmad.transport.transit.kit.departures.previewDepartures
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.departures.previewWithoutTimetable
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.minutes

/** It is 12:37. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class StopContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val stop = previewStop(TransportMode.CERCANIAS, "Madrid-Recoletos")
    private val clicks = mutableListOf<String>()
    private var directionId by mutableStateOf<Int?>(null)

    @Test
    fun `a line has its destination, the minutes that are left and its times`() {
        show(
            previewDepartures(
                departures = listOf(
                    previewDeparture("C1", "Aeropuerto T4", minutes = 3, delay = 3),
                    previewDeparture("C1", "Aeropuerto T4", minutes = 33),
                    previewDeparture("C1", "Aeropuerto T4", minutes = 90, isCancelled = true),
                ),
            ),
        )

        val row = hasText("Aeropuerto T4") and hasText("6 min") and hasText("12:40 12:43 · 13:10 · 14:07 cancelado")
        compose.onNode(row).assertIsDisplayed()
        compose.onNode(
            hasContentDescription("Línea C1") and hasContentDescription("En 6 minutos") and
                hasContentDescription("Tiempo real") and
                hasContentDescription("12:43 en vez de 12:40, 13:10, 14:07 cancelado"),
        ).assertIsDisplayed()
        compose.onNodeWithText("Tiempo real de las 12:37").assertIsDisplayed()
    }

    @Test
    fun `TalkBack says by itself only that the first line leaves in five minutes, and that it leaves now`() {
        val departures = previewDepartures(
            departures = listOf(
                previewDeparture("C1", "Aeropuerto T4", minutes = 6),
                previewDeparture("C5", "Móstoles-El Soto", minutes = 7),
            ),
        )
        var minutesLater by mutableIntStateOf(0)
        compose.setContent {
            TransporteMadridTheme {
                Content(
                    departures.copy(now = previewNow + minutesLater.minutes),
                    StopUiState.Found(stop, isFavourite = false, RefreshState.IDLE),
                )
            }
        }
        val spoken = (0..6).associateWith {
            minutesLater = it
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNodes()
                .flatMap { node -> node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() } }
                .joinToString()
        }

        assertEquals(
            mapOf(1 to "Línea C1, Aeropuerto T4, En 5 minutos", 6 to "Línea C1, Aeropuerto T4, Ahora"),
            spoken.filterValues { it.isNotEmpty() },
        )
    }

    @Test
    fun `offline it shows the timetable with a banner, and nothing looks live`() {
        val departures = listOf(previewDeparture("C1", "Aeropuerto T4", minutes = 3))
        show(previewDepartures(RealTimeState.UNAVAILABLE, departures, isTimetableStale = true))

        compose.onNodeWithText("Ahora no hay tiempo real", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Aeropuerto T4").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Tiempo real").assertCountEquals(0)

        compose.onNodeWithText("Actualizar el horario").performClick()
        compose.onNodeWithContentDescription("Actualizar las salidas").performClick()
        assertEquals(listOf("timetable", "refresh"), clicks)
    }

    @Test
    fun `the fares open from a stop`() {
        show(previewDepartures(), stateWithLines("40T0002C1", "10T0001C1"))

        compose.onNodeWithText("¿Cuánto cuesta el viaje?").performClick()

        assertEquals(listOf("fares"), clicks)
    }

    @Test
    fun `a station of another network has no fares, because those of the app are of Madrid`() {
        show(previewDepartures(), stateWithLines("40T0002C1"))

        compose.onNodeWithText("Madrid-Recoletos").assertIsDisplayed()
        compose.onNodeWithText("¿Cuánto cuesta el viaje?").assertDoesNotExist()
    }

    @Test
    fun `it says that there are no departures`() {
        show(previewDepartures(departures = emptyList()))

        compose.onNodeWithText("No hay salidas en las próximas 6 horas").assertIsDisplayed()
    }

    @Test
    fun `without a published timetable it does not say that there are no departures`() {
        show(previewWithoutTimetable())

        compose.onNodeWithText("La app no tiene horarios de Metro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No hay salidas", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Actualizar las salidas").assertDoesNotExist()
    }

    @Test
    fun `a line with every departure cancelled has no countdown`() {
        val departures = listOf(previewDeparture("C8", "Cercedilla", minutes = 3, isCancelled = true))
        show(previewDepartures(departures = departures))

        compose.onNode(hasText("Cercedilla") and hasText("Cancelado")).assertIsDisplayed()
        compose.onNodeWithText("3 min").assertDoesNotExist()
    }

    @Test
    fun `without a timetable it offers to download it, and a stop that disappeared is not found`() {
        val status = FeedStatus(TransportMode.CERCANIAS, null, hasLastUpdateFailed = false, isStale = false)
        val missing = Cached(null, status)
        val removed = Cached(null, status.copy(updatedAt = previewNow))

        RefreshState.entries.forEach {
            assertEquals(StopUiState.NoTimetable(it), stopState(missing, false, it, null, emptyList()))
        }
        assertEquals(StopUiState.NotFound, stopState(removed, false, RefreshState.IDLE, null, emptyList()))

        show(departures = null, state = StopUiState.NoTimetable(RefreshState.IDLE))
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("timetable"), clicks)
    }

    @Test
    fun `changing the direction changes the departures`() {
        val twoDirections = listOf(
            previewDeparture("27", "Embajadores", minutes = 3, direction = 0),
            previewDeparture("27", "Plaza de Castilla", minutes = 5, direction = 1),
        )
        show(previewDepartures(RealTimeState.UNSUPPORTED, twoDirections))
        compose.onNodeWithText("Todas").assertIsSelected()
        compose.onNodeWithText("Embajadores").assertIsDisplayed()
        compose.onNodeWithText("Plaza de Castilla").assertIsDisplayed()

        compose.onNodeWithText("Hacia Plaza de Castilla").performClick()

        compose.onNodeWithText("Hacia Plaza de Castilla").assertIsSelected()
        compose.onNodeWithText("Plaza de Castilla").assertIsDisplayed()
        compose.onNodeWithText("Embajadores").assertDoesNotExist()
    }

    @Test
    fun `with only one direction there is nothing to choose, and nothing is hidden`() {
        directionId = 1
        val oneDirection = listOf(previewDeparture("27", "Embajadores", minutes = 3, direction = 0))
        show(previewDepartures(RealTimeState.UNSUPPORTED, oneDirection))

        compose.onNodeWithText("Embajadores").assertIsDisplayed()
        compose.onNodeWithText("Todas").assertDoesNotExist()
    }

    @Test
    fun `only the departures of interurban buses warn that their data mixes the types of day`() {
        val busStop = previewStop(TransportMode.INTERURBAN_BUS, "MONCLOA", "17480")
        val bus = listOf(previewDeparture("641", "VALDEMORILLO", minutes = 3))
        var shownStop by mutableStateOf(busStop)
        var departures by mutableStateOf(previewDepartures(RealTimeState.UNSUPPORTED, bus))
        compose.setContent {
            TransporteMadridTheme {
                Content(departures, StopUiState.Found(shownStop, isFavourite = false, RefreshState.IDLE))
            }
        }
        val warning = compose.onNodeWithText("Los datos del CRTM mezclan", substring = true)
        warning.assertIsDisplayed()

        shownStop = stop
        warning.assertDoesNotExist()

        // There is nothing to doubt.
        shownStop = busStop
        departures = previewDepartures(RealTimeState.UNSUPPORTED, emptyList())
        warning.assertDoesNotExist()
    }

    @Test
    fun `the header has the code, the accessibility and the lines, which open`() {
        val busStop = previewStop(TransportMode.INTERURBAN_BUS, "MONCLOA", "17480")
        // Two routes of the same line.
        val routes = listOf(previewRoute("651", null), previewRoute("651", null).copy(id = "B"), previewRoute("C1", 0))
        val status = FeedStatus(TransportMode.INTERURBAN_BUS, previewNow, hasLastUpdateFailed = false, isStale = false)
        fun stateOf(isAccessible: Boolean?) = stopState(
            Cached(busStop.copy(isWheelchairAccessible = isAccessible), status),
            isFavourite = false,
            RefreshState.IDLE,
            directionId = null,
            routes,
        )
        var state by mutableStateOf(stateOf(isAccessible = true))
        compose.setContent { TransporteMadridTheme { Content(null, state) } }

        compose.onNodeWithText("Parada 17480").assertIsDisplayed()
        compose.onNodeWithText("Accesible en silla de ruedas").assertIsDisplayed()
        compose.onNodeWithText("2 líneas").assertIsDisplayed()
        compose.onNodeWithContentDescription("Línea 651").performClick()
        assertEquals(listOf("line 651"), clicks)

        state = stateOf(isAccessible = false)
        compose.onNodeWithText("No accesible en silla de ruedas").assertIsDisplayed()

        state = stateOf(isAccessible = null)
        compose.onNodeWithText("accesible", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `the text of a badge contrasts with the colour of its line`() {
        // C5, whose own text colour is white, and EMT.
        assertEquals(Color.Black, contentColourOn(Color(0xFFFECB00)))
        assertEquals(Color.White, contentColourOn(Color(0xFF0B5AA8)))
    }

    private fun stateWithLines(vararg routeIds: String) = StopUiState.Found(
        stop,
        isFavourite = false,
        RefreshState.IDLE,
        lines = routeIds.map { previewRoute("C1", colour = null).copy(id = it) },
    )

    private fun show(
        departures: DeparturesUiState?,
        state: StopUiState? = null,
    ) = compose.setContent {
        TransporteMadridTheme {
            Content(departures, state ?: StopUiState.Found(stop, isFavourite = false, RefreshState.IDLE, directionId))
        }
    }

    @Composable
    private fun Content(departures: DeparturesUiState?, state: StopUiState) {
        StopContent(
            mode = stop.mode,
            state = state,
            departures = departures,
            actions = StopActions(
                onBack = { clicks += "back" },
                onOpenRoute = { clicks += "line ${it.id}" },
                onToggleFavourite = { clicks += "favourite" },
                onRefresh = { clicks += "refresh" },
                onUpdateTimetable = { clicks += "timetable" },
                onSelectDirection = { directionId = it },
                onOpenFares = { clicks += "fares" },
            ),
        )
    }
}
