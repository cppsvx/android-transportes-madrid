package com.vxmad.transport.transit.kit.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.GeoArea
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R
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
    private val found = MapUiState.Found(listOf(stop))
    private var layers by mutableStateOf(TransportMode.entries.toSet())
    private val trees = PlaceLayer(
        id = "trees",
        nameRes = R.string.kit_nearby,
        iconRes = R.drawable.kit_ic_place,
        accent = { ModeAccent(Color.Green, Color.Black) },
        load = { PlaceLayerState(marks = null) },
    )
    private var placesOn by mutableStateOf(emptySet<String>())

    @Test
    fun `the state depends on the stops, and on whether they are being downloaded`() {
        fun state(stops: List<Stop>, refresh: RefreshState) =
            mapState(Cached(stops, FeedStatus(TransportMode.METRO, null, false, isStale = false)), refresh)

        assertEquals(MapUiState.Found(listOf(stop)), state(listOf(stop), RefreshState.RUNNING))
        RefreshState.entries.forEach { assertEquals(MapUiState.NoStops(it), state(emptyList(), it)) }
    }

    @Test
    fun `all the modes together show the stops that there are`() {
        val bus = previewStop(TransportMode.EMT_BUS, "Cibeles")
        val buses = MapUiState.Found(listOf(bus))
        val downloading = MapUiState.NoStops(RefreshState.RUNNING)
        val waiting = MapUiState.NoStops(RefreshState.WAITING)
        val missing = MapUiState.NoStops(RefreshState.IDLE)

        assertEquals(MapUiState.Found(listOf(stop, bus)), listOf(found, buses, missing).together())
        assertEquals(downloading, listOf(missing, waiting, downloading).together())
        assertEquals(waiting, listOf(missing, waiting).together())
        assertEquals(missing, listOf(missing, missing).together())
    }

    @Test
    fun `the modes of the map are behind a button, and the credits are not under it`() {
        show(found)

        compose.onNodeWithText("map with 1").assertIsDisplayed()
        compose.onNodeWithText("Renfe Operadora", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Autobús EMT").assertDoesNotExist()
    }

    @Test
    fun `the layers are removed and added one by one, without closing the sheet`() {
        show(found)
        compose.onNodeWithContentDescription("Capas del mapa").performClick()

        compose.onNodeWithText("Autobús EMT").assertIsOn().performClick()
        compose.onNodeWithText("Autobús EMT").assertIsOff()
        compose.onNodeWithText("Metro").assertIsOn().performClick()
        assertEquals(TransportMode.entries.toSet() - TransportMode.EMT_BUS - TransportMode.METRO, layers)

        compose.onNodeWithText("Metro").assertIsOff().performClick()
        assertEquals(TransportMode.entries.toSet() - TransportMode.EMT_BUS, layers)
    }

    @Test
    fun `only the modes of the place are offered, and the others are not lost`() {
        show(found, modesHere = listOf(TransportMode.CERCANIAS))
        compose.onNodeWithContentDescription("Capas del mapa").performClick()

        compose.onNodeWithText("Metro").assertDoesNotExist()
        compose.onNodeWithText("Autobús EMT").assertDoesNotExist()
        compose.onNodeWithText("Cercanías").assertIsOn().performClick()

        assertEquals(TransportMode.entries.toSet() - TransportMode.CERCANIAS, layers)
    }

    @Test
    fun `where there are no stops, the layers say so`() {
        show(found, modesHere = emptyList())
        compose.onNodeWithContentDescription("Capas del mapa").performClick()

        compose.onNodeWithText("La app no tiene nada en esta zona.").assertIsDisplayed()
    }

    @Test
    fun `the layers of places are off at first, and do not change the modes`() {
        show(found, places = listOf(trees))
        compose.onNodeWithContentDescription("Capas del mapa").performClick()

        compose.onNodeWithText("Paradas cercanas").assertIsOff().performClick()
        compose.onNodeWithText("Paradas cercanas").assertIsOn()
        assertEquals(setOf("trees"), placesOn)
        assertEquals(TransportMode.entries.toSet(), layers)

        compose.onNodeWithText("Paradas cercanas").performClick()
        assertEquals(emptySet<String>(), placesOn)
    }

    @Test
    fun `where there are only places, the layers do not say that there is nothing`() {
        show(found, modesHere = emptyList(), places = listOf(trees))
        compose.onNodeWithContentDescription("Capas del mapa").performClick()

        compose.onNodeWithText("La app no tiene nada en esta zona.").assertDoesNotExist()
        compose.onNodeWithText("Paradas cercanas").assertIsDisplayed()
    }

    @Test
    fun `the places are offered only around Madrid, or while nobody knows where the map is`() {
        val getafe = GeoArea(south = 40.30, west = -3.74, north = 40.31, east = -3.73)
        val valencia = GeoArea(south = 39.45, west = -0.40, north = 39.49, east = -0.35)

        assertEquals(listOf(trees), listOf(trees).offeredIn(null))
        assertEquals(listOf(trees), listOf(trees).offeredIn(getafe))
        assertEquals(emptyList<PlaceLayer>(), listOf(trees).offeredIn(valencia))
    }

    @Test
    fun `away from Madrid a layer that is on says and asks nothing, and it comes back`() {
        val on = setOf("trees")

        assertEquals(listOf(trees), PlacesChoice(offered = listOf(trees), on = on).shown)
        assertEquals(emptyList<PlaceLayer>(), PlacesChoice(offered = emptyList(), on = on).shown)
        assertEquals(emptyList<PlaceLayer>(), PlacesChoice(offered = listOf(trees)).shown)
    }

    @Test
    fun `a layer that is not offered here is not lost`() {
        placesOn = setOf("bikes")
        show(found, places = listOf(trees))
        compose.onNodeWithContentDescription("Capas del mapa").performClick()

        compose.onNodeWithText("Paradas cercanas").performClick()

        assertEquals(setOf("bikes", "trees"), placesOn)
    }

    @Test
    fun `with a layer of places there is a map without stops, which can still be downloaded`() {
        placesOn = setOf("trees")
        show(MapUiState.NoStops(RefreshState.IDLE), places = listOf(trees))

        compose.onNodeWithText("map with 0").assertIsDisplayed()
        compose.onNodeWithText("Todavía no se han descargado las paradas", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `with a layer of places, the map says that the stops are being downloaded`() {
        placesOn = setOf("trees")
        show(MapUiState.NoStops(RefreshState.RUNNING), places = listOf(trees))

        compose.onNodeWithText("map with 0").assertIsDisplayed()
        compose.onNodeWithText("Descargando las paradas…").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").assertDoesNotExist()
    }

    @Test
    fun `however long the notices are, the map and its layers can be reached`() {
        show(found, notice = { Text("no connection", Modifier.height(2000.dp)) })

        compose.onNodeWithText("no connection").assertIsDisplayed()
        compose.onNodeWithText("map with 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("Capas del mapa").assertIsDisplayed()
    }

    @Test
    fun `a layer is loaded only while it is on and offered`() {
        var loaded = 0
        val counted = PlaceLayer(trees.id, trees.nameRes, trees.iconRes, trees.accent) {
            DisposableEffect(Unit) {
                loaded++
                onDispose { loaded-- }
            }
            PlaceLayerState(marks = null)
        }
        var offered by mutableStateOf(listOf(counted))
        compose.setContent { PlacesChoice(offered, placesOn).load(user = null) }
        compose.runOnIdle { assertEquals(0, loaded) }

        placesOn = setOf("trees")
        compose.runOnIdle { assertEquals(1, loaded) }
        offered = emptyList()
        compose.runOnIdle { assertEquals(0, loaded) }
        offered = listOf(counted)
        compose.runOnIdle { assertEquals(1, loaded) }
        placesOn = emptySet()
        compose.runOnIdle { assertEquals(0, loaded) }
    }

    @Test
    fun `the layers of places are the same after the app comes back`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            var on by rememberPlacesOn()
            Text(on.joinToString().ifEmpty { "none" }, Modifier.clickable { on = on + "trees" })
        }
        compose.onNodeWithText("none").performClick()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("trees").assertIsDisplayed()
    }

    @Test
    fun `without layers there is still a map`() {
        layers = emptySet()
        show(MapUiState.Found(emptyList()))

        compose.onNodeWithText("map with 0").assertIsDisplayed()
        compose.onNodeWithContentDescription("Capas del mapa").assertIsDisplayed()
    }

    @Test
    fun `without the stops of a layer, others can be added`() {
        layers = setOf(TransportMode.METRO)
        show(MapUiState.NoStops(RefreshState.IDLE))

        compose.onNodeWithContentDescription("Capas del mapa").performClick()
        compose.onNodeWithText("Autobús EMT").performClick()

        assertEquals(setOf(TransportMode.METRO, TransportMode.EMT_BUS), layers)
    }

    @Test
    fun `without stops there is no map, but there is a way out`() {
        show(MapUiState.NoStops(RefreshState.IDLE))

        compose.onNodeWithText("map with", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `without a connection, it says that the download waits for one`() {
        show(MapUiState.NoStops(RefreshState.WAITING))

        compose.onNodeWithText("en cuanto haya conexión", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Reintentar").assertDoesNotExist()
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

    private fun show(
        state: MapUiState,
        modesHere: List<TransportMode> = TransportMode.entries,
        places: List<PlaceLayer> = emptyList(),
        notice: @Composable () -> Unit = {},
    ) = compose.setContent {
        TransporteMadridTheme {
            MapContent(
                state = state,
                layers = layers,
                onChangeLayers = { layers = it },
                onDownload = { clicks += "download" },
                modesHere = modesHere,
                notice = notice,
                places = PlacesChoice(offered = places, on = placesOn, onChange = { placesOn = it }),
            ) { stops, layersButton ->
                Column {
                    Text("map with ${stops.size}")
                    layersButton()
                }
            }
        }
    }
}
