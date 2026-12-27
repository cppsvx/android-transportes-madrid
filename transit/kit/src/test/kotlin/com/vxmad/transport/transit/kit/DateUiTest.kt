package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.departures.LineDepartures
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.DepartureRow
import com.vxmad.transport.transit.kit.departures.previewDepartures
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
class DateUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val phoneTimeZone = TimeZone.getDefault()
    private val evening = Instant.parse("2026-12-27T21:06:00Z")
    private val monday = LocalDate(2026, 12, 28)

    /** On the other side of the world, where it is already the next day. */
    @Before
    fun travel() = TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"))

    @After
    fun comeBack() = TimeZone.setDefault(phoneTimeZone)

    @Test
    @Config(qualifiers = "es-rES")
    fun `the dates are in Spanish, with the time of Madrid`() {
        assertEquals(listOf("27 dic, 22:06", "lunes, 28 de diciembre", "28 de diciembre de 2026"), dates())
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun `the dates are in English, also with 24 hours`() {
        assertEquals(listOf("Dec 27, 22:06", "Monday, December 28", "December 28, 2026"), dates())
    }

    @Test
    @Config(qualifiers = "en-rGB")
    fun `the order of the date is the one of the country`() {
        assertEquals(listOf("27 Dec, 22:06", "Monday 28 December", "28 December 2026"), dates())
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `on a phone in another language the dates are in Spanish, as the texts`() {
        assertEquals("lunes, 28 de diciembre", dates()[1])
    }

    @Test
    fun `the clocks change with Madrid, and not with the phone`() {
        // In March there is no 02:30, and in October there are two.
        assertEquals("01:59", Instant.parse("2026-03-29T00:59:00Z").toClock())
        assertEquals("03:00", Instant.parse("2026-03-29T01:00:00Z").toClock())
        assertEquals("02:30", Instant.parse("2026-10-25T00:30:00Z").toClock())
        assertEquals("02:30", Instant.parse("2026-10-25T01:30:00Z").toClock())
    }

    @Test
    @Config(qualifiers = "es-rES")
    fun `an update around the clock change has the time of that moment`() {
        val updates = listOf("2026-10-25T00:59:00Z", "2026-10-25T01:01:00Z").map(Instant::parse)

        assertEquals(listOf("25 oct, 02:59", "25 oct, 02:01"), texts { updates.map { formatDateAndTime(it) } })
    }

    @Test
    @Config(qualifiers = "es-rES")
    fun `the time that is left is in Spanish, also over a clock change`() {
        showDepartures()

        compose.onNodeWithText("Ahora").assertIsDisplayed()
        compose.onNodeWithContentDescription("En 20 minutos").assertIsDisplayed()
        compose.onNodeWithContentDescription("03:50").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun `the time that is left is in English, also over a clock change`() {
        showDepartures()

        compose.onNodeWithText("Now").assertIsDisplayed()
        compose.onNodeWithContentDescription("In 20 minutes").assertIsDisplayed()
        compose.onNodeWithContentDescription("03:50").assertIsDisplayed()
    }

    private fun dates() = texts { listOf(formatDateAndTime(evening), formatDay(monday), formatDate(monday)) }

    private fun texts(content: @Composable () -> List<String>): List<String> {
        var texts = emptyList<String>()
        compose.setContent { texts = content() }
        compose.waitForIdle()
        return texts
    }

    /** At 01:50 of the night when the clocks go from 02:00 to 03:00. */
    private fun showDepartures() {
        val now = Instant.parse("2026-03-29T00:50:00Z")
        compose.setContent {
            TransporteMadridTheme {
                Column {
                    listOf(Duration.ZERO, 20.minutes, 1.hours).forEach {
                        DepartureRow(TransportMode.CERCANIAS, lineAt(now + it), now)
                    }
                }
            }
        }
    }

    private fun lineAt(time: Instant): LineDepartures {
        val line = previewDepartures().board.directions.first().lines.first()
        val departure = line.departures.first { !it.isCancelled }
        return line.copy(departures = listOf(departure.copy(scheduled = time, predicted = null)))
    }
}
