package com.vxmad.transport.transit.kit.map

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewDeparture
import com.vxmad.transport.transit.kit.departures.previewDepartures
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stop.StopActions
import com.vxmad.transport.transit.kit.stop.StopUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The map itself needs a device: here a text takes its place. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class MapContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val stop = previewStop(TransportMode.CERCANIAS, "Madrid-Recoletos")
    private val clicks = mutableListOf<String>()
    private val found = MapUiState.Found(listOf(stop), listOf(TransportMode.CERCANIAS))
    private var mode by mutableStateOf<TransportMode?>(null)

    @Test
    fun `the state depends on the stops, and on whether the operator publishes them`() {
        fun state(stops: List<Stop>, refresh: RefreshState) =
            mapState(Cached(stops, FeedStatus(TransportMode.METRO, null, false, isStale = false)), refresh)

        assertEquals(
            MapUiState.Found(listOf(stop), listOf(TransportMode.METRO)),
            state(listOf(stop), RefreshState.RUNNING),
        )
        assertEquals(MapUiState.Unavailable(TransportMode.METRO), state(emptyList(), RefreshState.UNAVAILABLE))
        assertEquals(MapUiState.NoStops(isDownloading = true), state(emptyList(), RefreshState.RUNNING))
        assertEquals(MapUiState.NoStops(isDownloading = false), state(emptyList(), RefreshState.IDLE))
    }

    @Test
    fun `all the modes together show the stops that there are`() {
        val bus = previewStop(TransportMode.EMT_BUS, "Cibeles")
        val buses = MapUiState.Found(listOf(bus), listOf(TransportMode.EMT_BUS))
        val metro = MapUiState.Unavailable(TransportMode.METRO)
        val downloading = MapUiState.NoStops(isDownloading = true)
        val missing = MapUiState.NoStops(isDownloading = false)

        assertEquals(
            MapUiState.Found(listOf(stop, bus), listOf(TransportMode.CERCANIAS, TransportMode.EMT_BUS)),
            listOf(metro, found, buses, missing).together(),
        )
        assertEquals(downloading, listOf(metro, missing, downloading).together())
        assertEquals(missing, listOf(metro, missing, missing).together())
        // A mode on its own says why it has no stops.
        assertEquals(metro, listOf(metro).together())
    }

    @Test
    fun `it starts with every mode, lets choose one, and credits the operators of the stops`() {
        show(found)

        compose.onNodeWithText("Todos").assertIsSelected()
        compose.onNodeWithText("map with 1").assertIsDisplayed()
        compose.onNodeWithText("Renfe Operadora", substring = true).assertIsDisplayed()

        compose.onNodeWithText("Autobús EMT").performClick()

        compose.onNodeWithText("Autobús EMT").assertIsSelected()
        assertEquals(TransportMode.EMT_BUS, mode)
    }

    @Test
    fun `without stops there is no map, but there is a way out`() {
        show(MapUiState.NoStops(isDownloading = false))

        compose.onNodeWithText("map with", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `a mode without data says so`() {
        show(MapUiState.Unavailable(TransportMode.METRO))

        compose.onNodeWithText("Metro todavía no está en el mapa", substring = true).assertIsDisplayed()
        // The others can still be chosen.
        compose.onNodeWithText("Cercanías").performClick()
        assertEquals(TransportMode.CERCANIAS, mode)
    }

    @Test
    fun `a stop opens with its name, its star and its next departures`() {
        compose.setContent {
            TransporteMadridTheme {
                StopSheetContent(
                    mode = stop.mode,
                    state = StopUiState.Found(stop, isFavourite = false, RefreshState.IDLE),
                    departures = previewDepartures(
                        departures = listOf(previewDeparture("C1", "Aeropuerto T4", minutes = 3)),
                    ),
                    actions = StopActions({}, {}, { clicks += "favourite" }, {}, {}, {}),
                )
            }
        }

        compose.onNodeWithText("Madrid-Recoletos").assertIsDisplayed()
        compose.onNode(hasText("Aeropuerto T4") and hasText("3 min")).assertIsDisplayed()
        compose.onNodeWithContentDescription("Madrid-Recoletos, favorita").performClick()
        assertEquals(listOf("favourite"), clicks)
    }

    @Test
    fun `the button says whether the map follows the user, or is looking for them`() {
        var isFollowing by mutableStateOf(false)
        var isSearching by mutableStateOf(true)
        compose.setContent {
            TransporteMadridTheme { FollowButton(isFollowing, isSearching, onClick = { isFollowing = true }) }
        }
        compose.onNodeWithContentDescription("Buscando tu ubicación…").assertIsNotSelected()

        isSearching = false
        compose.onNodeWithContentDescription("Seguir mi ubicación").assertIsNotSelected().performClick()

        compose.onNodeWithContentDescription("Seguir mi ubicación").assertIsSelected()
    }

    private fun show(state: MapUiState) = compose.setContent {
        TransporteMadridTheme {
            MapContent(
                state = state,
                mode = mode,
                onSelectMode = { mode = it },
                onDownload = { clicks += "download" },
            ) { stops -> Text("map with ${stops.size}") }
        }
    }
}
