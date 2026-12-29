package com.vxmad.transport.feature.planner.journey

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.LiveItinerary
import com.vxmad.transport.core.common.planner.RideUpdate
import com.vxmad.transport.core.common.planner.withUpdates
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.planner.previewItineraries
import com.vxmad.transport.feature.planner.previewRide
import com.vxmad.transport.feature.planner.previewTime
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1600dp")
class JourneyContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `a late train has its new arrival and how late it is`() {
        show(previewJourney(RideUpdate(mapOf(0 to 4.minutes))))

        // At the stop where the user gets off.
        assertDescribed("10:17 en vez de 10:13")
        assertDescribed("4 minutos de retraso")
        // At the end of the journey, because the walks and Metro come later too.
        assertDescribed("10:49 en vez de 10:45")
        compose.onNodeWithText("Sal en 6 min").assertIsDisplayed()
        compose.onNodeWithText("Tiempo real de las 10:00").assertIsDisplayed()
    }

    @Test
    fun `TalkBack says by itself only that there are five minutes to leave, and that it is time to`() {
        var minutesLater by mutableIntStateOf(0)
        val journey = previewJourney()
        compose.setContent { Content(journey.copy(now = previewTime + minutesLater.minutes)) }

        val spoken = (0..6).filter {
            minutesLater = it
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
                .fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals(listOf(1, 6), spoken)
    }

    @Test
    fun `a train on time says so`() {
        show(previewJourney(RideUpdate(mapOf(0 to 0.minutes))))

        assertDescribed("Puntual")
        compose.onNodeWithText("10:13").assertIsDisplayed()
    }

    @Test
    fun `without real time there is no delay, and it says why`() {
        show(previewJourney(realTime = RealTimeState.UNAVAILABLE))

        compose.onNodeWithText("Ahora no hay tiempo real", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Puntual").assertDoesNotExist()
    }

    @Test
    fun `with a cancelled train it offers to search again`() {
        show(previewJourney(RideUpdate(emptyMap(), isCancelled = true)))

        compose.onNodeWithText("Cancelado").assertIsDisplayed()
        compose.onNodeWithText("Sal en 6 min").assertDoesNotExist()
        compose.onNodeWithText("Volver a buscar").performClick()
        assertEquals(listOf("again"), clicks)
    }

    @Test
    fun `it says that a connection is missed`() {
        val stops = listOf("Sol", "Atocha", "Alcalá").map { previewStop(TransportMode.CERCANIAS, it) }
        val journey = Itinerary(
            listOf(
                previewRide("C4", listOf(stops[0] to 0, stops[1] to 3)),
                previewRide("C2", listOf(stops[1] to 8, stops[2] to 44)),
            ),
        )
        val live = LiveItinerary(journey.withUpdates(mapOf(0 to RideUpdate(mapOf(0 to 10.minutes)))))
        show(JourneyUiState(live, previewTime))

        compose.onNodeWithText("No llegas a tiempo").assertIsDisplayed()
        compose.onNodeWithText("Volver a buscar").assertIsDisplayed()
    }

    @Test
    fun `the stops in between open and close, and each stop opens`() {
        val stops = listOf("Sol", "Atocha", "Alcalá").map { previewStop(TransportMode.CERCANIAS, it) }
        val ride = previewRide("C2", stops.zip(listOf(0, 3, 44)))
        show(JourneyUiState(LiveItinerary(Itinerary(listOf(ride)).withUpdates(emptyMap())), previewTime))

        compose.onNodeWithText("Atocha").assertDoesNotExist()
        compose.onNodeWithText("Ver 1 parada intermedia").performClick()
        compose.onNodeWithText("Atocha").performClick()
        compose.onNodeWithText("Ocultar las paradas intermedias").performClick()
        compose.onNodeWithText("Atocha").assertDoesNotExist()
        assertEquals(listOf(stops[1].id), clicks)
    }

    @Test
    fun `a journey with an interurban bus warns that its data mixes the types of day`() {
        val stops = listOf("Moncloa", "El Escorial").map { previewStop(TransportMode.INTERURBAN_BUS, it) }
        val journey = Itinerary(listOf(previewRide("664", stops.zip(listOf(0, 60)))))
        show(JourneyUiState(LiveItinerary(journey.withUpdates(emptyMap())), previewTime))

        compose.onNodeWithText("Los datos del CRTM mezclan", substring = true).assertIsDisplayed()
    }

    @Test
    fun `each ride has its map`() {
        show(previewJourney())

        val buttons = compose.onAllNodesWithText("Ver en el mapa")
        buttons.assertCountEquals(2)
        buttons.onFirst().performClick()
        assertEquals(listOf("map 1"), clicks)
    }

    @Test
    fun `the map says that the operator gives no path`() {
        val ride = previewItineraries().first().rides.first()
        compose.setContent {
            TransporteMadridTheme { RideMapContent(ride, RideMapUiState.Found(path = null), onBack = {}) {} }
        }

        compose.onNodeWithText("El operador no publica todo el recorrido", substring = true).assertIsDisplayed()
    }

    /** What TalkBack reads. More than one thing can have it. */
    private fun assertDescribed(text: String) {
        compose.onAllNodesWithContentDescription(text).onFirst().assertIsDisplayed()
    }

    private fun show(state: JourneyUiState) = compose.setContent { Content(state) }

    @Composable
    private fun Content(state: JourneyUiState) {
        TransporteMadridTheme {
            JourneyContent(
                state = state,
                isStepFree = false,
                navigation = JourneyNavigation({}, {}, { clicks += it.id }),
                onShowOnMap = { clicks += "map $it" },
                onSearchAgain = { clicks += "again" },
            )
        }
    }
}
