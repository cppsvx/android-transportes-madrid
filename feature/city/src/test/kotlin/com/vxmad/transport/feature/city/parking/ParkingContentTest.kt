package com.vxmad.transport.feature.city.parking

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.parking.FreeSpacesState
import com.vxmad.transport.core.common.parking.OpeningHours
import com.vxmad.transport.core.common.parking.Parking
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.location.ListOrigin
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The map itself needs a device: here a text takes its place. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1700dp")
class ParkingContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()
    private var view by mutableStateOf(ParkingView.LIST)

    @Test
    fun `each car park says its free spaces and its price, or that nobody knows them`() {
        show(previewParking())

        listOf(
            "Jacinto Benavente" to "Completo · 1 h: 2,33 €",
            "Plaza Mayor" to "33 plazas libres · 1 h: 2,42 €",
            "Olavide" to "1 plaza libre · Máximo: 32,00 €",
            "Encuentro" to "Plazas libres sin datos · Tarifas sin datos",
            "Amparo" to "Plazas libres sin datos · Tarifas sin datos claros",
        ).forEach { (name, details) ->
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithText(details.withPriceSpaces()).assertIsDisplayed()
        }
        compose.onNodeWithText("Tarifas del 27 de diciembre de 2026", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Ayuntamiento de Madrid (CC BY 4.0)", substring = true).assertIsDisplayed()

        compose.onNodeWithText("Olavide").performClick()
        assertEquals(listOf("99"), clicks)
    }

    @Test
    fun `the list goes by district`() {
        show(previewParking())

        assertInOrder("Centro", "Amparo", "Jacinto Benavente", "Plaza Mayor", "Chamberí", "Olavide", "Moratalaz")
    }

    @Test
    fun `with a location the nearest districts and car parks go first`() {
        val olavide = previewParking().carParks.first { it.carPark.name == "Olavide" }.carPark.place
        show(previewParking(), ListOrigin(olavide))

        assertInOrder("Chamberí", "Olavide", "Centro", "Jacinto Benavente", "Moratalaz")
        compose.onNodeWithText("0 m").assertIsDisplayed()
    }

    @Test
    fun `without a connection the car parks and the rates are there, and the free spaces are not zero`() {
        val offline = previewParking().let { parking ->
            parking.copy(
                carParks = parking.carParks.map { it.copy(freeSpaces = null) },
                freeSpaces = FreeSpacesState.UNAVAILABLE,
            )
        }
        show(offline)

        compose.onNodeWithText("Ahora no se pueden saber las plazas libres").assertIsDisplayed()
        compose.onNodeWithText("Plazas libres sin datos · 1 h: 2,33 €".withPriceSpaces()).assertIsDisplayed()
        compose.onAllNodesWithText("Completo", substring = true).assertCountEquals(0)

        compose.onNodeWithText("Reintentar").performClick()
        compose.onNodeWithContentDescription("Actualizar las plazas libres").performClick()
        assertEquals(listOf("refresh", "refresh"), clicks)
    }

    @Test
    fun `the map has all the car parks, and says what its colours mean`() {
        show(previewParking())

        compose.onNodeWithText("Mapa").performClick()

        compose.onNodeWithText("map with 5").assertIsDisplayed()
        listOf("Más de 10 plazas", "De 1 a 10", "Completo", "Sin datos").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun `a car park opens with its address, its hours and its rates`() {
        open("Plaza Mayor")

        compose.onNodeWithText("Plaza Mayor s/n · Centro · 160 m").assertIsDisplayed()
        compose.onNodeWithText("33 plazas libres").assertIsDisplayed()
        compose.onNodeWithText("Actualizado", substring = true).assertIsDisplayed()
        compose.onNodeWithText("De lunes a viernes, 24 horas").assertIsDisplayed()
        compose.onNodeWithText("Tarifas del 27 de diciembre de 2026", substring = true).assertIsDisplayed()
        listOf(
            "30 min" to "1,28 €",
            "1 h" to "2,42 €",
            "2 h" to "5,09 €",
            "24 h" to "32,50 €",
            "Hasta 30 min" to "0,0425 € por minuto",
            "Hasta 1 h 30 min" to "0,0381 € por minuto",
            "Hasta 11 h" to "0,0508 € por minuto",
            "Hasta 24 h" to "32,50 € en total",
        ).forEach { (time, price) -> assertRow(time, price) }

        compose.onNodeWithText("Cómo llegar").performClick()
        assertEquals(listOf("directions"), clicks)
    }

    @Test
    fun `a car park without rates, or with strange ones, says so instead of a table`() {
        open("Amparo")

        compose.onNodeWithText("Tarifas sin datos claros").assertIsDisplayed()
        compose.onAllNodesWithText("por minuto", substring = true).assertCountEquals(0)
    }

    @Test
    fun `the hours say the days`() {
        val hours = OpeningHours(setOf(DayOfWeek.SATURDAY, DayOfWeek.MONDAY), LocalTime(10, 0), LocalTime(22, 0))
        val texts = listOf(hours, hours.copy(days = DayOfWeek.entries.toSet()))
        compose.setContent { texts.forEach { Text(hoursText(it)) } }

        compose.onNodeWithText("Lunes, sábado, de 10:00 a 22:00").assertExists()
        compose.onNodeWithText("Todos los días, de 10:00 a 22:00").assertExists()
    }

    private fun open(name: String) {
        val carPark = previewParking().carParks.first { it.carPark.name == name }
        compose.setContent {
            TransporteMadridTheme {
                CarParkSheetContent(
                    nearby = NearbyCarPark(carPark, distanceMetres = 164.0),
                    onDirections = { clicks += "directions" },
                )
            }
        }
    }

    private fun assertRow(name: String, value: String) {
        val row = hasText(name) and hasText(value.withPriceSpaces())
        compose.onNode(row).assertIsDisplayed()
    }

    /** Android writes a space that does not break the line before the symbol of the euro. */
    private fun String.withPriceSpaces() = replace(" €", "\u00A0€")

    private fun assertInOrder(vararg names: String) {
        val tops = names.map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertTrue("$tops", tops.zipWithNext().all { (first, second) -> first < second })
    }

    private fun show(parking: Parking, origin: ListOrigin = ListOrigin()) = compose.setContent {
        TransporteMadridTheme {
            ParkingContent(
                state = ParkingUiState(parking),
                view = view,
                origin = origin,
                actions = ParkingActions(
                    onRefresh = { clicks += "refresh" },
                    onSelectView = { view = it },
                    onOpenCarPark = { clicks += it },
                ),
            ) { carParks -> Text("map with ${carParks.size}") }
        }
    }
}
