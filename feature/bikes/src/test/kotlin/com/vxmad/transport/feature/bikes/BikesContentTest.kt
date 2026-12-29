package com.vxmad.transport.feature.bikes

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeAvailability
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.location.ListOrigin
import com.vxmad.transport.transit.kit.location.LocationProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The map itself needs a device: here a text takes its place. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1500dp")
class BikesContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()
    private var view by mutableStateOf(BikesView.LIST)

    @Test
    fun `each station says what it has, or why it cannot be used`() {
        show(previewBikes())

        listOf(
            "2 - Metro Callao" to "5 bicis · 21 anclajes libres",
            "3 - Plaza Conde Suchil" to "1 bici · 1 anclaje libre",
            "4 - Malasaña" to "13 bicis · no se pueden dejar bicis",
            "10 - Sol" to "Fuera de servicio",
            "11 - Jacinto Benavente" to "Sin datos de esta estación",
        ).forEach { (name, availability) ->
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithText(availability).assertIsDisplayed()
        }
        compose.onNodeWithText("Powered by", substring = true).assertDoesNotExist()
        compose.onNodeWithText("10 - Sol").performClick()
        assertEquals(listOf("10 - Sol"), clicks)
    }

    @Test
    fun `an area without docks does not look full`() {
        val area = BikeAvailability(bikes = 2, docks = null, canTake = true, canLeave = true)
        show(previewBikes().copy(stations = listOf(previewStation("PALACIO", area))))

        compose.onNodeWithText("2 bicis · zona sin anclajes").assertIsDisplayed()
    }

    @Test
    fun `without a connection it says so, and can try again`() {
        show(SystemBikes(BikeSystem.BICIMAD, BikesState.UNAVAILABLE))

        compose.onAllNodesWithText("Actualizado", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Reintentar").performClick()
        compose.onNodeWithContentDescription("Actualizar las estaciones").performClick()

        assertEquals(listOf("refresh", "refresh"), clicks)
    }

    @Test
    fun `the map has all the stations, and says what its colours mean`() {
        show(previewBikes())

        compose.onNodeWithText("Mapa").performClick()

        compose.onNodeWithText("map with 5").assertIsDisplayed()
        listOf("Más de 3 bicis", "De 1 a 3", "Ninguna", "Sin servicio o sin datos").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun `without a location the stations go in the order of their numbers`() {
        val names = listOf("10 - Sol", "2 - Metro Callao", "100 - Goya")
        val stations = names.map { previewStation(it, availability = null) }
        show(previewBikes().copy(stations = stations), user = ListOrigin(canAsk = true))

        assertInOrder("2 - Metro Callao", "10 - Sol", "100 - Goya")
        compose.onNodeWithText("Ver primero las más cercanas").performClick()
        assertEquals(listOf("location"), clicks)
    }

    @Test
    fun `with a location the nearest ones go first, with their distance`() {
        val place = GeoPoint(latitude = 40.4169, longitude = -3.7035)
        val near = previewStation("10 - Sol", availability = null).copy(place = place)
        val far = previewStation("2 - Metro Callao", availability = null)
            .copy(place = place.copy(latitude = place.latitude + 0.01))
        show(previewBikes().copy(stations = listOf(far, near)), user = ListOrigin(place))

        assertInOrder("10 - Sol", "2 - Metro Callao")
        compose.onNodeWithText("0 m").assertIsDisplayed()
        compose.onNodeWithText("1,1 km").assertIsDisplayed()
        compose.onNodeWithText("Ver primero las más cercanas").assertDoesNotExist()
    }

    @Test
    fun `if the location cannot be used, it says why`() {
        show(previewBikes(), user = ListOrigin(problem = LocationProblem.DISABLED))

        compose.onNodeWithText("Activar la ubicación").performClick()

        assertEquals(listOf("solve DISABLED"), clicks)
        compose.onNodeWithText("2 - Metro Callao").assertIsDisplayed()
    }

    @Test
    fun `a station opens with its operator, its address, what it has and its star`() {
        val station = previewStations().first().copy(address = "Calle Miguel Moya, 1")
        compose.setContent {
            TransporteMadridTheme {
                BikeStationSheetContent(
                    nearby = NearbyBikes(station, distanceMetres = 164.0),
                    updatedAt = previewBikes().updatedAt,
                    isFavourite = false,
                    onToggleFavourite = { clicks += "star" },
                )
            }
        }

        compose.onNodeWithText("2 - Metro Callao").assertIsDisplayed()
        compose.onNodeWithText("BiciMAD · Calle Miguel Moya, 1 · 160 m").assertIsDisplayed()
        compose.onNodeWithText("5 bicis · 21 anclajes libres").assertIsDisplayed()
        compose.onNodeWithText("Actualizado", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("2 - Metro Callao, favorita").assertIsOff().performClick()
        assertEquals(listOf("star"), clicks)
    }

    @Test
    fun `with several operators all their stations are in the list, and each one says its own`() {
        show(previewBikes(), bibo())
        compose.onNodeWithText("BiciMAD · 5 bicis · 21 anclajes libres").assertIsDisplayed()
        compose.onNodeWithText("Bibo · 2 bicis · zona sin anclajes").assertIsDisplayed()
    }

    @Test
    fun `the map says which stations are of each operator`() {
        view = BikesView.MAP
        show(previewBikes(), bibo())

        compose.onNodeWithText("map with 6").assertIsDisplayed()
        // Only the ring of the legend: there is no filter by operator.
        compose.onAllNodesWithText("Bibo").assertCountEquals(1)
        compose.onAllNodesWithText("BiciMAD").assertCountEquals(0)
    }

    @Test
    fun `if only one operator answers, it says which one is missing`() {
        show(previewBikes(), SystemBikes(BikeSystem.BIBO, BikesState.UNAVAILABLE))

        compose.onNodeWithText("2 - Metro Callao").assertIsDisplayed()
        compose.onNodeWithText("Ahora no se puede saber cuántas bicis hay en: Bibo").assertIsDisplayed()
    }

    @Test
    fun `the stations of BicinRivas say their operator, also when it does not answer`() {
        var rivas by mutableStateOf(
            previewBikes().copy(
                system = BikeSystem.RIVAS,
                stations = previewStations().take(1).map { it.copy(ref = BikeStationRef(BikeSystem.RIVAS, "1")) },
            ),
        )
        compose.setContent {
            TransporteMadridTheme {
                BikesContent(BikesUiState(listOf(bibo(), rivas)), view, ListOrigin(), BikesActions()) {}
            }
        }
        compose.onNodeWithText("BicinRivas · 5 bicis · 21 anclajes libres").assertIsDisplayed()

        rivas = SystemBikes(BikeSystem.RIVAS, BikesState.UNAVAILABLE)

        compose.onNodeWithText("Ahora no se puede saber cuántas bicis hay en: BicinRivas").assertIsDisplayed()
    }

    private fun bibo(): SystemBikes {
        val area = BikeAvailability(bikes = 2, docks = null, canTake = true, canLeave = true)
        val station = previewStation("PALACIO", area).copy(ref = BikeStationRef(BikeSystem.BIBO, "PALACIO"))
        return previewBikes().copy(system = BikeSystem.BIBO, stations = listOf(station))
    }

    private fun assertInOrder(vararg names: String) {
        val tops = names.map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertTrue("$tops", tops.zipWithNext().all { (first, second) -> first < second })
    }

    private fun show(vararg bikes: SystemBikes, user: ListOrigin = ListOrigin()) = compose.setContent {
        TransporteMadridTheme {
            BikesContent(
                state = BikesUiState(bikes.toList()),
                view = view,
                user = user,
                actions = BikesActions(
                    onRefresh = { clicks += "refresh" },
                    onSelectView = { view = it },
                    onOpenStation = { clicks += it.id },
                    onUseLocation = { clicks += "location" },
                    onSolve = { clicks += "solve $it" },
                ),
            ) { stations -> Text("map with ${stations.size}") }
        }
    }
}
