package com.vxmad.transport.transit.kit.favourites

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewDeparture
import com.vxmad.transport.transit.kit.departures.previewDepartures
import com.vxmad.transport.transit.kit.departures.previewWithoutTimetable
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** It is 12:37. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class FavouriteStopsTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()
    private var favourites by mutableStateOf<List<FavouriteStop>?>(null)

    private val atocha = favourite("Atocha", "Aranjuez")
    private val sol = favourite("Sol", "Parla")
    private val chamartin = favourite("Chamartín", "Alcobendas")

    @Test
    fun `a favourite has its next departures, and opens`() {
        show(listOf(atocha))

        compose.onNodeWithText("Atocha").assertIsDisplayed()
        compose.onNode(hasText("Aranjuez") and hasText("5 min")).assertIsDisplayed()
        compose.onNodeWithText("Origen de los datos: Renfe", substring = true).assertIsDisplayed()

        compose.onNodeWithText("Atocha").performClick()
        assertEquals(listOf("open Atocha"), clicks)
    }

    @Test
    fun `only the direction that the user chose is shown`() {
        val departures = listOf(
            previewDeparture("27", "Embajadores", minutes = 3, direction = 0),
            previewDeparture("27", "Plaza de Castilla", minutes = 5, direction = 1),
        )
        val stop = previewStop(TransportMode.EMT_BUS, "Cibeles")
        show(listOf(previewFavourite(stop, previewDepartures(departures = departures), directionId = 1)))

        compose.onNodeWithText("Plaza de Castilla").assertIsDisplayed()
        compose.onNodeWithText("Embajadores").assertDoesNotExist()
    }

    @Test
    fun `only the departures of interurban buses say that their timetable is not confirmed`() {
        val stop = previewStop(TransportMode.INTERURBAN_BUS, "MONCLOA")
        val bus = previewDepartures(departures = listOf(previewDeparture("641", "VALDEMORILLO", minutes = 3)))
        show(listOf(previewFavourite(stop, bus)))
        compose.onNodeWithText("Horario sin confirmar", substring = true).assertIsDisplayed()

        favourites = listOf(atocha)
        compose.onNodeWithText("Horario sin confirmar", substring = true).assertDoesNotExist()

        // There is nothing to doubt.
        favourites = listOf(previewFavourite(stop, previewDepartures(departures = emptyList())))
        compose.onNodeWithText("MONCLOA").assertIsDisplayed()
        compose.onNodeWithText("Horario sin confirmar", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a station of Metro says that it has no timetable`() {
        show(listOf(previewFavourite(previewStop(TransportMode.METRO, "Sol"), previewWithoutTimetable())))

        compose.onNodeWithText("Sin horarios publicados", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No hay salidas", substring = true).assertDoesNotExist()
    }

    @Test
    fun `dragging a favourite down puts it after the others`() {
        show(listOf(atocha, sol, chamartin))

        drag(atocha, to = chamartin)

        assertEquals(listOf("Sol, Chamartín, Atocha"), clicks)
        assertOrder("Sol", "Chamartín", "Atocha")
    }

    @Test
    fun `dragging a favourite up puts it before the others`() {
        show(listOf(atocha, sol, chamartin))

        drag(chamartin, to = atocha)

        assertEquals(listOf("Chamartín, Atocha, Sol"), clicks)
        assertOrder("Chamartín", "Atocha", "Sol")
    }

    @Test
    fun `the handle opens a menu that moves a favourite without dragging`() {
        show(listOf(atocha, sol, chamartin))

        openMenu("Sol")
        compose.onNodeWithText("Mover hacia abajo").assertIsDisplayed()
        compose.onNodeWithText("Mover hacia arriba").performClick()

        assertEquals(listOf("Sol, Atocha, Chamartín"), clicks)
        assertOrder("Sol", "Atocha", "Chamartín")
        compose.onNodeWithText("Mover hacia arriba").assertDoesNotExist()
    }

    @Test
    fun `the menu has only the moves that are possible`() {
        show(listOf(atocha, sol))

        openMenu("Atocha")

        compose.onNodeWithText("Mover hacia abajo").assertIsDisplayed()
        compose.onNodeWithText("Mover hacia arriba").assertDoesNotExist()
    }

    @Test
    fun `with only one favourite there is nothing to move`() {
        show(listOf(atocha))

        compose.onNodeWithContentDescription("Mover Atocha").assertDoesNotExist()
    }

    @Test
    fun `TalkBack can move them without dragging`() {
        show(listOf(atocha, sol))
        assertEquals(listOf("Mover hacia abajo"), moves("Atocha").map { it.label })

        compose.runOnUiThread { moves("Sol").single { it.label == "Mover hacia arriba" }.action() }

        assertEquals(listOf("Sol, Atocha"), clicks)
        assertOrder("Sol", "Atocha")
    }

    @Test
    fun `a stop that disappeared can be removed`() {
        show(listOf(atocha.copy(stop = atocha.stop.copy(value = null))))

        compose.onNodeWithText("Esta parada ya no está", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Aranjuez").assertDoesNotExist()
        compose.onNodeWithContentDescription("Cercanías, favorita").performClick()

        assertEquals(listOf("toggle Atocha"), clicks)
    }

    @Test
    fun `offline there is a warning and a way to try again`() {
        show(listOf(atocha.copy(departures = previewDepartures(RealTimeState.UNAVAILABLE))))

        compose.onNodeWithText("Ahora no hay tiempo real", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Actualizar las salidas").performClick()

        assertEquals(listOf("refresh"), clicks)
    }

    @Test
    fun `without favourites it says how to add them, but not while they are being read`() {
        show(null)
        compose.onNodeWithText("Paradas favoritas").assertDoesNotExist()

        favourites = emptyList()
        compose.onNodeWithText("márcala con la estrella", substring = true).assertIsDisplayed()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a new order does not read the stops again, and a removed one disappears`() =
        runTest(UnconfinedTestDispatcher()) {
            val byRef = listOf(atocha, sol).associateBy { it.ref }
            val refs = MutableStateFlow(listOf(atocha.ref, sol.ref))
            val reads = mutableListOf<StopRef>()
            var latest = emptyList<FavouriteStop>()
            favouriteStops(refs) { ref ->
                flow {
                    reads += ref
                    emit(byRef.getValue(ref))
                }
            }.onEach { latest = it }.launchIn(backgroundScope)
            assertEquals(listOf(atocha, sol), latest)

            refs.value = listOf(sol.ref, atocha.ref)
            assertEquals(listOf(sol, atocha), latest)
            assertEquals(2, reads.size)

            refs.value = listOf(sol.ref)
            assertEquals(listOf(sol), latest)

            refs.value = emptyList()
            assertTrue(latest.isEmpty())
        }

    private fun favourite(name: String, destination: String) = previewFavourite(
        stop = previewStop(TransportMode.CERCANIAS, name),
        departures = previewDepartures(departures = listOf(previewDeparture("C3", destination, minutes = 5))),
    )

    private fun show(shown: List<FavouriteStop>?) {
        favourites = shown
        val actions = FavouriteStopsActions(
            onOpenStop = { clicks += "open ${it.id}" },
            onToggleFavourite = { clicks += "toggle ${it.id}" },
            onReorder = { order ->
                clicks += order.joinToString { it.id }
                favourites = order.map { ref -> favourites.orEmpty().single { it.ref == ref } }
            },
            onRefresh = { clicks += "refresh" },
        )
        compose.setContent {
            TransporteMadridTheme {
                val listState = rememberLazyListState()
                val section = favouriteStopsSection(listState, favourites, actions)
                LazyColumn(state = listState) { section() }
            }
        }
    }

    private fun openMenu(name: String) = compose.onNodeWithContentDescription("Mover $name")
        .assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()

    /** In several steps, as a finger does. */
    private fun drag(favourite: FavouriteStop, to: FavouriteStop) {
        val distance = with(compose.density) { (handle(to).top - handle(favourite).top).toPx() }
        compose.onNodeWithTag(dragHandleTag(favourite.key), useUnmergedTree = true).performTouchInput {
            down(center)
            // The first pixels only start the gesture.
            moveBy(Offset(0f, if (distance > 0) viewConfiguration.touchSlop else -viewConfiguration.touchSlop))
            repeat(10) { moveBy(Offset(0f, distance * 1.1f / 10)) }
            up()
        }
        compose.waitForIdle()
    }

    private fun handle(favourite: FavouriteStop) =
        compose.onNodeWithTag(dragHandleTag(favourite.key), useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun moves(name: String) =
        compose.onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]

    private fun assertOrder(vararg names: String) {
        val tops = names.map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
    }
}
