package com.vxmad.transport.core.network.gtfsrt

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.network.gtfs.GtfsStopTime
import com.vxmad.transport.core.network.gtfs.GtfsTime
import com.vxmad.transport.core.network.gtfs.GtfsTripTimes
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * A trip leaves A at 12:00, B at 12:10 (it arrives at 12:08) and C at 12:20, and ends at D at 12:30.
 * It is 12:05 on 2026-12-24.
 */
class TripUpdateMatcherTest {
    private val madrid = TimeZone.of("Europe/Madrid")
    private val today = LocalDate(2026, 12, 24)
    private val route = Route(TransportMode.CERCANIAS, "R1", "C1", longName = null, colour = null, textColour = null)
    private val trip = GtfsTripTimes(
        "T1",
        listOf(
            stop("A", 1, "12:00"),
            stop("B", 2, "12:10", arrival = "12:08"),
            stop("C", 3, "12:20"),
            stop("D", 4, "12:30"),
        ),
    )

    @Test
    fun `the arrival at the next stop, which is all that Renfe gives, moves the rest of the trip`() {
        val update = update(stops = listOf(arrivalAt("B", "12:13")))

        assertEquals(listOf(null, 5.minutes, 5.minutes), listOf("A", "B", "C").map { match(it, update).delay })
        assertEquals(at("12:15"), match("B", update).predicted)
        assertEquals(at("12:10"), match("B", update).scheduled)
    }

    @Test
    fun `a train that arrives early does not leave early, but one that says so does`() {
        assertEquals(Duration.ZERO, match("B", update(stops = listOf(arrivalAt("B", "12:05")))).delay)

        val departure = stopUpdate("B", departure = TimeUpdate(at("12:09"), delay = null))
        assertEquals((-1).minutes, match("B", update(stops = listOf(departure))).delay)
    }

    @Test
    fun `each stop uses the last update until it`() {
        val update = update(
            stops = listOf(
                stopUpdate("A", departure = TimeUpdate(time = null, delay = 2.minutes)),
                stopUpdate("C", departure = TimeUpdate(time = null, delay = 6.minutes)),
            ),
        )

        assertEquals(
            listOf(2.minutes, 2.minutes, 6.minutes),
            listOf("A", "B", "C").map { match(it, update).delay },
        )
    }

    @Test
    fun `without stops the delay of the trip is used`() {
        assertEquals(3.minutes, match("B", update().copy(delay = 3.minutes)).delay)
    }

    @Test
    fun `without an update there is only the timetable`() {
        val departure = match("B", update().copy(tripId = "ANOTHER"))

        assertNull(departure.predicted)
        assertNull(departure.delay)
        assertEquals(at("12:10"), departure.time)
        assertEquals(false, departure.isCancelled)
    }

    @Test
    fun `from a stop without data on, there is only the timetable`() {
        val update = update(
            stops = listOf(arrivalAt("A", "12:05"), StopUpdate("B", null, null, null, StopStatus.NO_DATA)),
        )

        assertEquals(5.minutes, match("A", update).delay)
        assertNull(match("B", update).predicted)
        assertNull(match("C", update).predicted)
    }

    @Test
    fun `a cancelled trip keeps its time and has no prediction`() {
        val departure = match("B", update(TripStatus.CANCELLED))

        assertTrue(departure.isCancelled)
        assertNull(departure.predicted)
        assertEquals(at("12:10"), departure.scheduled)
    }

    @Test
    fun `a stop that is skipped is cancelled only there`() {
        val update = update(
            stops = listOf(arrivalAt("A", "12:04"), StopUpdate("B", null, null, null, StopStatus.SKIPPED)),
        )

        assertTrue(match("B", update).isCancelled)
        assertEquals(false, match("C", update).isCancelled)
        assertEquals(4.minutes, match("C", update).delay)
    }

    @Test
    fun `an update is only for its day`() {
        val tomorrow = LocalDate(2026, 12, 25)
        val arrival = listOf(arrivalAt("B", "12:13"))

        // With the date, with the time of a stop, and with nothing but the time of the feed.
        val updates = listOf(
            update(stops = arrival).copy(startDate = today),
            update(stops = arrival),
            update(TripStatus.CANCELLED),
        )
        updates.forEach { update ->
            val isLive = listOf(today, tomorrow).map { day ->
                val departure = matcher(update).match("B", listOf(scheduled("B", day))).single()
                departure.isCancelled || departure.delay != null
            }
            assertEquals("$update", listOf(true, false), isLive)
        }
    }

    @Test
    fun `after midnight, an update without a date is for the trip of the day before`() {
        val feed = RealTimeFeed(Instant.parse("2026-12-24T23:30:00Z"), listOf(update(TripStatus.CANCELLED)))
        val matcher = TripUpdateMatcher(feed, LiveTimetable(mapOf("T1" to trip), emptyMap(), emptyMap()), madrid)

        assertTrue(matcher.match("B", listOf(scheduled("B"))).single().isCancelled)
    }

    @Test
    fun `a stop that the trip visits twice is told apart by its order`() {
        val circle = GtfsTripTimes("T1", listOf(stop("A", 1, "12:00"), stop("B", 2, "12:10"), stop("A", 3, "12:20")))
        val update = update(stops = listOf(arrivalAt("A", "12:00"), arrivalAt("B", "12:10"), arrivalAt("A", "12:27")))
        val matcher = matcher(update, circle)

        val departures = matcher.match(
            "A",
            listOf(
                scheduled("A", sequence = 1, time = at("12:00")),
                scheduled("A", sequence = 3, time = at("12:20")),
            ),
        )
        assertEquals(listOf(Duration.ZERO, 7.minutes), departures.map { it.delay })
    }

    @Test
    fun `an added trip appears among the others, except at its last stop`() {
        val added = update(
            TripStatus.ADDED,
            stops = listOf(arrivalAt("B", "12:07"), arrivalAt("C", "12:17"), arrivalAt("D", "12:27")),
        ).copy(tripId = "EXTRA", routeId = "R1", directionId = 1)

        val departures = matcher(added).match("B", listOf(scheduled("B")))

        assertEquals(
            LiveDeparture(
                tripId = "EXTRA",
                serviceDay = today,
                route = route,
                destination = "Stop D",
                directionId = 1,
                stopSequence = null,
                scheduled = null,
                predicted = at("12:07"),
                isCancelled = false,
            ),
            departures.first(),
        )
        assertEquals(listOf("EXTRA", "T1"), departures.map { it.tripId })
        assertEquals(emptyList<LiveDeparture>(), matcher(added).match("D", emptyList()))
        assertEquals(emptyList<LiveDeparture>(), matcher(added).match("A", emptyList()))
    }

    private fun match(stopId: String, update: TripUpdate) =
        matcher(update).match(stopId, listOf(scheduled(stopId))).single()

    private fun matcher(update: TripUpdate, times: GtfsTripTimes = trip) = TripUpdateMatcher(
        RealTimeFeed(at("12:05"), listOf(update)),
        LiveTimetable(mapOf("T1" to times), mapOf("R1" to route), mapOf("D" to "Stop D")),
        madrid,
    )

    private fun update(status: TripStatus = TripStatus.SCHEDULED, stops: List<StopUpdate> = emptyList()) = TripUpdate(
        tripId = "T1",
        routeId = null,
        directionId = null,
        startDate = null,
        status = status,
        delay = null,
        stops = stops,
    )

    private fun arrivalAt(stopId: String, time: String) =
        stopUpdate(stopId, arrival = TimeUpdate(at(time), delay = null))

    private fun stopUpdate(stopId: String, arrival: TimeUpdate? = null, departure: TimeUpdate? = null) =
        StopUpdate(stopId, sequence = null, arrival, departure, StopStatus.SCHEDULED)

    private fun scheduled(stopId: String, day: LocalDate = today): ScheduledDeparture {
        val stop = trip.stopTimes.first { it.stopId == stopId }
        return scheduled(stopId, stop.sequence, checkNotNull(stop.departure).on(day, madrid), day)
    }

    private fun scheduled(stopId: String, sequence: Int, time: Instant, day: LocalDate = today) = ScheduledDeparture(
        tripId = "T1",
        serviceDay = day,
        route = route,
        destination = "To D from $stopId",
        directionId = 0,
        stopSequence = sequence,
        time = time,
    )

    private fun stop(id: String, sequence: Int, departure: String, arrival: String = departure) =
        GtfsStopTime(id, sequence, time(arrival), time(departure), isPickupAllowed = true)

    private fun at(time: String) = time(time).on(today, madrid)

    private fun time(text: String) = checkNotNull(GtfsTime.parse("$text:00"))
}
