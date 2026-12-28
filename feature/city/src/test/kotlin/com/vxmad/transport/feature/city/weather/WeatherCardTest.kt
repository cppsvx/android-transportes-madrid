package com.vxmad.transport.feature.city.weather

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.toClock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.hours

/** It is 17:30 in Madrid in [previewWeather]. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1700dp")
class WeatherCardTest {
    @get:Rule
    val compose = createComposeRule()

    private var retries = 0

    @Test
    fun `it has the weather now and its time in Madrid`() {
        show(previewWeather())

        compose.onNodeWithText("12°").assertIsDisplayed()
        compose.onNodeWithText("Parcialmente nublado").assertIsDisplayed()
        compose.onNodeWithText("Actualizado: 17:30").assertIsDisplayed()
        compose.onAllNodesWithText("Open-Meteo.com", substring = true).assertCountEquals(0)
    }

    @Test
    fun `each of the next hours is read at once, and those that have passed are not there`() {
        show(previewWeather())

        val rain = hasContentDescription("Lluvia") and hasContentDescription("Probabilidad de lluvia: 60 %")
        compose.onNode(hasText("18:00") and hasText("11°") and rain).assertIsDisplayed()
        compose.onAllNodesWithText("17:00").assertCountEquals(0)

        val later = previewWeather().run { copy(at = at + 1.hours) }
        assertEquals("19:00", nextHours(later).first().time.toClock())
    }

    @Test
    fun `tomorrow has its temperatures, its sky and its rain`() {
        show(previewWeather())

        val tomorrow = hasText("Mañana") and hasText("De -1° a 9° · Niebla") and hasText("Probabilidad de lluvia: 5 %")
        compose.onNode(tomorrow).assertIsDisplayed()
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
        show(WeatherState.Unavailable)

        compose.onNodeWithText("Ahora no se puede saber el tiempo").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun `it says that it is looking for the weather`() {
        show(WeatherState.Loading)

        compose.onNodeWithText("Buscando el tiempo…").assertIsDisplayed()
        compose.onAllNodesWithText("Reintentar").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "en-w400dp-h1700dp")
    fun `it is in English too`() {
        show(previewWeather())

        compose.onNodeWithText("Weather in Madrid").assertIsDisplayed()
        compose.onNodeWithText("Partly cloudy").assertIsDisplayed()
        compose.onNode(hasText("Tomorrow") and hasText("From -1° to 9° · Fog")).assertIsDisplayed()
    }

    private fun show(state: WeatherState) = compose.setContent {
        TransporteMadridTheme { WeatherCard(state, onRetry = { retries++ }) }
    }
}
