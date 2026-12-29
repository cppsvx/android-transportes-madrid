package com.vxmad.transport.feature.planner

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.matchedWith
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.alerts.ActiveAlerts
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.alerts.previewAlert
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class JourneysContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `Sol to Barajas has its lines, its walks and what is approximate`() {
        show(JourneysUiState.Found(previewItineraries()))

        assertCard(
            "10:06 – 10:45 | 39 min | 100 m | 40 m | 30 m | 10:08 en Sol | 1 transbordo · Tiempos aproximados",
            signs = listOf("Cercanías", "Línea C3", "Metro", "Línea 8"),
        )
        assertCard(
            "11:00 – 12:05 | 1 h 5 min | 11:00 en Sol | Sin transbordos",
            signs = listOf("Cercanías", "Línea C1"),
        )
        compose.onNodeWithText("Nadie publica los horarios de Metro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Las distancias a pie son aproximadas", substring = true).assertIsDisplayed()

        compose.onNodeWithText("11:00 – 12:05").performClick()
        compose.onNodeWithContentDescription("Volver a buscar").performClick()
        assertEquals(listOf("1", "again"), clicks)
    }

    @Test
    fun `Chamberí to Alcalá goes by Metro and by train`() {
        val iglesia = previewStop(TransportMode.METRO, "Iglesia")
        val solMetro = previewStop(TransportMode.METRO, "Sol")
        val sol = previewStop(TransportMode.CERCANIAS, "Sol")
        val atocha = previewStop(TransportMode.CERCANIAS, "Atocha")
        val alcala = previewStop(TransportMode.CERCANIAS, "Alcalá de Henares")
        val journey = Itinerary(
            listOf(
                previewWalk(null, iglesia, metres = 240, start = 0, end = 4),
                previewRide("1", listOf(iglesia to 8, solMetro to 16)),
                previewWalk(solMetro, sol, metres = 60, start = 16, end = 17),
                previewRide("C4", listOf(sol to 22, atocha to 25)),
                previewRide("C2", listOf(atocha to 31, alcala to 67)),
                previewWalk(alcala, null, metres = 810, start = 67, end = 79),
            ),
        )
        show(JourneysUiState.Found(listOf(journey)))

        assertCard(
            "10:00 – 11:19 | 1 h 19 min | 240 m | 60 m | 810 m | 10:08 en Iglesia" +
                " | 2 transbordos · Tiempos aproximados",
            signs = listOf("Línea 1", "Línea C4", "Línea C2"),
        )
    }

    @Test
    fun `a ride with alerts has their number, and the others do not`() {
        val journeys = previewItineraries()
        val lift = previewAlert("Ascensor", stops = listOf(journeys[1].rides.first().calls.first().stop))
        val delays = previewAlert("Demoras", lines = listOf("C3"))
        val rides = journeys.flatMap { it.rides }.filter { it.route.mode == TransportMode.CERCANIAS }
        val alerts = listOf(lift, delays)
            .matchedWith(rides.map { it.route }, rides.flatMap { it.calls }.map { it.stop }.distinct(), previewTime)
        show(JourneysUiState.Found(journeys), alerts = ActiveAlerts(alerts))

        // Both start in Sol, where the lift is.
        assertCard("10:06 – 10:45", signs = listOf("Línea C3", "2 avisos", "Línea 8"))
        assertCard("11:00 – 12:05", signs = listOf("Línea C1", "1 aviso"))
    }

    @Test
    fun `Atocha to El Escorial can be a single train`() {
        val atocha = previewStop(TransportMode.CERCANIAS, "Atocha")
        val escorial = previewStop(TransportMode.CERCANIAS, "El Escorial")
        // The way between the platforms is not worth saying.
        val journey = Itinerary(
            listOf(
                previewWalk(null, atocha, metres = 3, start = 5, end = 5),
                previewRide("C8", listOf(atocha to 5, escorial to 70)),
            ),
        )
        show(JourneysUiState.Found(listOf(journey)))

        assertCard(
            "10:05 – 11:10 | 1 h 5 min | 10:05 en Atocha | Sin transbordos",
            signs = listOf("Cercanías", "Línea C8"),
        )
        compose.onNodeWithText("0 m").assertDoesNotExist()
        compose.onNodeWithText("Nadie publica los horarios de Metro", substring = true).assertDoesNotExist()
    }

    @Test
    fun `only the journeys with interurban buses warn that their data mixes the types of day`() {
        var journeys by mutableStateOf(previewItineraries())
        compose.setContent { TransporteMadridTheme { Notes(journeys, isStepFree = false) } }
        compose.onNodeWithText("Los datos del CRTM mezclan", substring = true).assertDoesNotExist()

        val stops = listOf("Moncloa", "El Escorial").map { previewStop(TransportMode.INTERURBAN_BUS, it) }
        journeys = journeys + Itinerary(listOf(previewRide("664", stops.zip(listOf(0, 60)))))
        compose.onNodeWithText("Los datos del CRTM mezclan", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a short way can be all on foot`() {
        show(JourneysUiState.Found(listOf(Itinerary(listOf(previewWalk(null, null, metres = 640, 0, 10))))))

        assertCard("10:00 – 10:10 | 10 min | 640 m | Todo a pie", signs = emptyList())
    }

    @Test
    fun `it says when there is no journey`() {
        show(JourneysUiState.Found(emptyList()))

        compose.onNodeWithText("No hay ninguna ruta a esa hora", substring = true).assertIsDisplayed()
    }

    @Test
    fun `with accessible stops it says so, and what the app does not know`() {
        show(JourneysUiState.Found(previewItineraries()), form = previewForm().copy(isStepFree = true))

        compose.onNodeWithText("Solo paradas accesibles", substring = true).assertIsDisplayed()
        compose.onNodeWithText("La app no sabe si hay escaleras", substring = true).assertIsDisplayed()
    }

    @Test
    fun `it says when there is no journey with accessible stops`() {
        show(JourneysUiState.Found(emptyList()), form = previewForm().copy(isStepFree = true))

        compose.onNodeWithText("No hay ninguna ruta solo con paradas accesibles", substring = true).assertIsDisplayed()
    }

    @Test
    fun `it says which modes are missing`() {
        val missing = FeedStatus(TransportMode.METRO, updatedAt = null, hasLastUpdateFailed = true, isStale = true)
        show(JourneysUiState.Found(previewItineraries()), data = DataUiState(listOf(missing), RefreshState.IDLE))

        compose.onNodeWithText("Estas rutas no usan Metro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Descargar los datos").performClick()
        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `without timetables it offers to download them`() {
        show(JourneysUiState.NoTimetables)

        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `without the location it says how to give it`() {
        show(JourneysUiState.NotPlanned, MyPlace.Unknown(LocationProblem.DENIED, onRequest = {}))

        compose.onNodeWithText("Dar permiso en los ajustes").assertIsDisplayed()
    }

    /** A card with all the [texts] and the [signs], which TalkBack reads by their names. */
    private fun assertCard(texts: String, signs: List<String>) {
        val matchers = texts.split(" | ").map { hasText(it) } + signs.map { hasContentDescription(it) }
        compose.onNode(matchers.reduce(SemanticsMatcher::and)).assertIsDisplayed()
    }

    private fun show(
        state: JourneysUiState,
        myPlace: MyPlace = MyPlace.NotNeeded,
        data: DataUiState = DataUiState(emptyList(), RefreshState.IDLE),
        form: PlannerForm = previewForm(),
        alerts: ActiveAlerts = ActiveAlerts(emptyList()),
    ) = compose.setContent {
        TransporteMadridTheme {
            CompositionLocalProvider(LocalActiveAlerts provides alerts) {
                JourneysContent(
                    form = form,
                    state = state,
                    myPlace = myPlace,
                    data = data,
                    actions = JourneysActions({}, { clicks += "$it" }, { clicks += "again" }, { clicks += "download" }),
                )
            }
        }
    }
}
