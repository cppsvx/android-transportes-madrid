package com.vxmad.transport.feature.widgets

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.transit.kit.previewRoute
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

class WidgetContentTest {
    private val departures = LiveDepartures(
        departures = listOf(
            departure("C1", "Aeropuerto T4", minutes = 3, delay = 4),
            departure("C5", "Móstoles", minutes = 5, isCancelled = true),
            departure("C5", "Móstoles", minutes = 20),
            departure("C1", "Aeropuerto T4", minutes = 33),
            departure("C1", "Príncipe Pío", minutes = 1, direction = 1),
        ),
        realTime = RealTimeState.LIVE,
        updatedAt = testNow,
    )

    @Test
    fun `each line has its times, with their delays and cancellations`() {
        val lines = departures.toWidgetLines(testNow, directionId = 0)

        assertEquals(listOf("C5" to "Móstoles", "C1" to "Aeropuerto T4"), lines.map { it.name to it.destination })
        assertEquals(listOf(WidgetTime(at(5), isCancelled = true), WidgetTime(at(20))), lines[0].times)
        assertEquals(listOf(WidgetTime(at(7)), WidgetTime(at(33))), lines[1].times)
    }

    @Test
    fun `without a direction there are the lines of all of them`() {
        val lines = departures.toWidgetLines(testNow, directionId = null)

        assertEquals(listOf("Príncipe Pío", "Móstoles", "Aeropuerto T4"), lines.map { it.destination })
    }

    @Test
    fun `what has left since the last refresh is not shown, and the others change their order`() {
        val content = testContent(lines = departures.toWidgetLines(testNow, directionId = 0))

        val later = content.linesFrom(at(10))

        assertEquals(listOf("C5", "C1"), later.map { it.name })
        assertEquals(listOf(at(20), at(33)), later.map { it.times.single().time })
        assertEquals(emptyList<WidgetLine>(), content.linesFrom(at(40)))
    }

    @Test
    fun `it is real time only if the operator says something about the stop`() {
        val scheduled = departures.copy(departures = listOf(departure("C1", "Aeropuerto T4", minutes = 3)))

        assertEquals(WidgetSource.REAL_TIME, departures.widgetSource(isStale = true))
        assertEquals(WidgetSource.TIMETABLE, scheduled.widgetSource(isStale = false))
        assertEquals(WidgetSource.STALE_TIMETABLE, scheduled.widgetSource(isStale = true))
    }

    @Test
    fun `the saved content is the same when it is read`() {
        val content = testContent(lines = departures.toWidgetLines(testNow, directionId = null))
        val preferences = mutablePreferencesOf()

        preferences.chooseStop(content.stopId)
        preferences.save(content)

        assertEquals(content.stopId, preferences.stopId)
        assertEquals(content, preferences.content)
    }

    @Test
    fun `another stop does not show the departures of the last one`() {
        val content = testContent()
        val preferences = mutablePreferencesOf()
        preferences.chooseStop(content.stopId)
        preferences.save(content)

        preferences.chooseStop("17000")
        assertNull(preferences.content)

        // They were being read when the user chose the other one.
        preferences.save(content)
        assertNull(preferences.content)
        assertEquals("17000", preferences.stopId)
    }

    @Test
    fun `what another version of the app saved is ignored`() {
        assertNull(mutablePreferencesOf().content)
        assertNull(mutablePreferencesOf(stringPreferencesKey("content") to """{"stop":1}""").content)
    }

    private fun at(minutes: Int) = testNow + minutes.minutes

    private fun departure(
        line: String,
        destination: String,
        minutes: Int,
        delay: Int? = null,
        isCancelled: Boolean = false,
        direction: Int = 0,
    ) = LiveDeparture(
        tripId = "$line-$minutes",
        serviceDay = LocalDate(2026, 12, 24),
        route = previewRoute(line, colour = 0x75B6E0),
        destination = destination,
        directionId = direction,
        stopSequence = 1,
        scheduled = at(minutes),
        predicted = delay?.let { at(minutes + it) },
        isCancelled = isCancelled,
    )
}
