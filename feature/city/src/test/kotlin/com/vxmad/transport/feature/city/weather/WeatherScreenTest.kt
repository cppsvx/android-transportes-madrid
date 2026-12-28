package com.vxmad.transport.feature.city.weather

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.location.ListOrigin
import com.vxmad.transport.transit.kit.location.LocationProblem
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.hours

/** It is 17:30 in Toledo in [previewWeather]. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1700dp")
class WeatherScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var retries = 0
    private var requests = 0

    @Test
    fun `it has the town, the weather now and its time`() {
        show(previewWeather())

        compose.onNodeWithText("El tiempo en Toledo").assertIsDisplayed()
        val now = hasText("12°") and hasText("Parcialmente nublado") and hasText("Actualizado: 17:30")
        compose.onNode(now).assertIsDisplayed()
        compose.onAllNodesWithText("Open-Meteo.com", substring = true).assertCountEquals(0)
    }

    @Test
    fun `each of the next hours is read at once, and those that have passed are not there`() {
        show(previewWeather())

        val rain = hasText("Lluvia") and hasContentDescription("Probabilidad de lluvia: 60 %")
        compose.onNode(hasText("18:00") and hasText("11°") and rain).assertIsDisplayed()
        compose.onAllNodesWithText("17:00").assertCountEquals(0)

        val later = previewWeather().run { copy(at = at + 1.hours) }
        assertEquals("19:00", nextHours(later).first().time.toClock(later.town.timeZone))
    }

    @Test
    fun `the hours go one below the other`() {
        show(previewWeather())

        val first = compose.onNode(hasText("18:00")).fetchSemanticsNode().boundsInRoot
        val second = compose.onNode(hasText("19:00")).fetchSemanticsNode().boundsInRoot
        assertEquals(first.left, second.left, 0f)
        assertTrue("$first $second", first.bottom <= second.top)
    }

    @Test
    @Config(qualifiers = "es-w360dp-h1700dp")
    fun `the labels are right above their columns`() {
        show(previewWeather())

        val temperature = boundsOf(hasText("11°"))
        val rain = boundsOf(hasContentDescription("Probabilidad de lluvia: 60 %"))
        val temperatureLabel = boundsOf(hasText("Temp."))
        // The first one is the label: the others are the sky of some hours.
        val rainLabel = boundsOf(hasText("Lluvia"))
        assertEquals(temperature.left to temperature.right, temperatureLabel.left to temperatureLabel.right)
        assertEquals(rain.left to rain.right, rainLabel.left to rainLabel.right)
        assertTrue(rainLabel.bottom <= rain.top)
    }

    @Test
    fun `without chances of rain there is no label for them`() {
        val unknown = previewWeather().run {
            copy(forecast = forecast.copy(hours = forecast.hours.map { it.copy(sky = null, rainChance = null) }))
        }
        show(unknown)

        compose.onNodeWithText("Temp.").assertIsDisplayed()
        compose.onAllNodesWithText("Lluvia").assertCountEquals(0)
    }

    @Test
    fun `the times and the days are those of the town`() {
        val canary = Town("Arona", GeoPoint(28.1, -16.68), TimeZone.of("Atlantic/Canary"))
        // It is 00:30 of the 28th in Madrid, and 23:30 of the 27th there.
        val state = previewWeather().run { copy(town = canary, at = at + 7.hours) }
        show(state)

        compose.onNodeWithText("Actualizado: 16:30", substring = true).assertIsDisplayed()
        assertEquals("2026-12-28", tomorrowOf(state).toString())
    }

    @Test
    fun `without a location it offers to use it`() {
        show(previewWeather(), ListOrigin(canAsk = true))

        compose.onNodeWithText("El servicio del tiempo recibe qué municipio es", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Usar mi ubicación").performClick()
        assertEquals(1, requests)
    }

    @Test
    fun `with the location there is nothing to ask`() {
        show(previewWeather())

        compose.onAllNodesWithText("Usar mi ubicación").assertCountEquals(0)
    }

    @Test
    fun `if the location is off, there is a button to turn it on, and the weather`() {
        show(previewWeather(), ListOrigin(problem = LocationProblem.DISABLED))

        compose.onNodeWithText("Activar la ubicación").assertIsDisplayed()
        compose.onNodeWithText("El tiempo en Toledo").assertIsDisplayed()
    }

    @Test
    fun `it says that it is looking for the location`() {
        show(WeatherState.Loading(town = null))

        compose.onNodeWithText("Buscando tu ubicación…").assertIsDisplayed()
        compose.onNodeWithText("El tiempo").assertIsDisplayed()
    }

    @Test
    fun `tomorrow has its temperatures, its sky and its rain`() {
        show(previewWeather())

        compose.onNodeWithText("Mañana").assertIsDisplayed()
        val tomorrow = hasText("De -1° a 9° · Niebla") and hasText("Probabilidad de lluvia: 5 %")
        compose.onNode(tomorrow).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "es-w400dp-h200dp")
    fun `on a short screen it scrolls to what does not fit`() {
        show(previewWeather())

        compose.onNode(hasText("Mañana")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `tomorrow is a day of Madrid`() {
        // It is 00:30 of the 28th there, and still the 27th in UTC.
        val afterMidnight = previewWeather().run { copy(at = at + 7.hours) }

        assertEquals("2026-12-29", tomorrowOf(afterMidnight).toString())
    }

    @Test
    fun `what the source does not say is not invented`() {
        val unknown = previewWeather().run {
            val now = forecast.now.copy(sky = null)
            copy(forecast = forecast.copy(now = now, hours = emptyList(), days = emptyList()))
        }
        show(unknown)

        compose.onNodeWithText("12°").assertIsDisplayed()
        compose.onAllNodesWithText("Parcialmente nublado").assertCountEquals(0)
        compose.onAllNodesWithText("Mañana").assertCountEquals(0)
    }

    @Test
    fun `without a connection it says so, and the user can try again`() {
        show(WeatherState.Unavailable(previewTown))

        compose.onNodeWithText("Ahora no se puede saber el tiempo").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun `it says that it is looking for the weather`() {
        show(WeatherState.Loading(previewTown))

        compose.onNodeWithText("Buscando el tiempo…").assertIsDisplayed()
        compose.onAllNodesWithText("Reintentar").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "en-w400dp-h1700dp")
    fun `it is in English too`() {
        show(previewWeather())

        compose.onNodeWithText("Weather in Toledo").assertIsDisplayed()
        compose.onNode(hasText("12°") and hasText("Partly cloudy")).assertIsDisplayed()
        compose.onNodeWithText("From -1° to 9° · Fog").assertIsDisplayed()
    }

    /** Of the first one, from the top. */
    private fun boundsOf(matcher: SemanticsMatcher): Rect =
        compose.onAllNodes(matcher, useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot

    private fun show(state: WeatherState, origin: ListOrigin = ListOrigin(place = previewTown.centre)) =
        compose.setContent {
            TransporteMadridTheme {
                WeatherContent(state, origin, WeatherActions({ retries++ }, { requests++ }, onSolve = {}))
            }
        }
}
