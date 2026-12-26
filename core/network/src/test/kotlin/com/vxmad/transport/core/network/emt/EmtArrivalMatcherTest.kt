package com.vxmad.transport.core.network.emt

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class EmtArrivalMatcherTest {
    private val noon = Instant.parse("2026-12-24T11:00:00Z")
    private val routes = listOf("1", "001", "25").associateWith(::route)
    private val matcher = EmtArrivalMatcher(routes, TimeZone.of("Europe/Madrid"))

    @Test
    fun `each bus takes the nearest departure of its line, whatever the case and the accents`() {
        val result = match(
            listOf(bus("25", "PLAZA ESPANA", 7), bus("25", "PLAZA ESPANA", 18)),
            listOf(departure("A", "25", "Plaza España", 5), departure("B", "25", "Plaza España", 20)),
        )

        assertEquals(listOf("A" to 2.minutes, "B" to (-2).minutes), result.map { it.tripId to it.delay })
        assertEquals("Plaza España", result.first().destination)
    }

    @Test
    fun `a departure that no expected bus will make is left out, and the later ones stay`() {
        val result = match(
            listOf(bus("1", "Prosperidad", 8), bus("1", "Prosperidad", 20)),
            listOf(5, 12, 19, 26).map { departure("T$it", "1", "Prosperidad", it) },
        )

        assertEquals(listOf("T5", "T19", "T26"), result.map { it.tripId })
        assertNull(result.last().predicted)
    }

    @Test
    fun `the two directions of a line are not mixed`() {
        val result = match(
            listOf(bus("1", "CRISTO REY", 6)),
            listOf(departure("A", "1", "Prosperidad", 5), departure("B", "1", "Cristo Rey", 9)),
        )

        assertEquals(mapOf("A" to null, "B" to noon + 6.minutes), result.associate { it.tripId to it.predicted })
    }

    @Test
    fun `a bus that ends its way before is found by its line, and keeps its destination`() {
        val result = match(
            listOf(bus("1", "CIBELES", 6)),
            listOf(departure("A", "1", "Prosperidad", 5)),
        )

        assertEquals(listOf("A" to 1.minutes), result.map { it.tripId to it.delay })
        assertEquals("CIBELES", result.single().destination)
    }

    @Test
    fun `lines 1 and 001 are different`() {
        val result = match(listOf(bus("001", "Atocha", 5)), listOf(departure("A", "1", "Atocha", 5)))

        assertEquals(listOf("001", "1"), result.map { it.route?.id })
        assertNull(result.first().scheduled)
        assertNull(result.last().predicted)
    }

    @Test
    fun `a bus far from the timetable is an added one`() {
        val result = match(listOf(bus("1", "Prosperidad", 5)), listOf(departure("A", "1", "Prosperidad", 21)))

        val added = result.first()
        assertNull(added.scheduled)
        assertEquals(noon + 5.minutes, added.predicted)
        assertEquals(LocalDate(2026, 12, 24), added.serviceDay)
        assertEquals("Prosperidad", added.destination)
        assertEquals("A", result.last().tripId)
    }

    @Test
    fun `without buses it gives the timetable`() {
        val departure = departure("A", "1", "Prosperidad", 5)

        assertEquals(listOf(LiveDeparture.of(departure)), match(emptyList(), listOf(departure)))
    }

    private fun match(buses: List<EmtArrival>, scheduled: List<ScheduledDeparture>) =
        matcher.match(buses, scheduled).sortedBy { it.time }

    private fun bus(line: String, destination: String, minute: Int) =
        EmtArrival(line, destination, noon + minute.minutes)

    private fun departure(tripId: String, line: String, destination: String, minute: Int) = ScheduledDeparture(
        tripId = tripId,
        serviceDay = LocalDate(2026, 12, 24),
        route = route(line),
        destination = destination,
        directionId = 0,
        stopSequence = 1,
        time = noon + minute.minutes,
    )

    private fun route(line: String) = Route(TransportMode.EMT_BUS, id = line, shortName = line, null, null, null)
}
