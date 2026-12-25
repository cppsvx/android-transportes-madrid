package com.vxmad.transport.core.network.gtfsrt

import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.network.gtfs.GtfsStopTime
import com.vxmad.transport.core.network.gtfs.GtfsTime
import com.vxmad.transport.core.network.gtfs.GtfsTripTimes
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Real cases of the feed of 2026-12-26 at 00:31:39 in Madrid. */
class RenfeTripUpdatesTest {
    private val madrid = TimeZone.of("Europe/Madrid")
    private val friday = LocalDate(2026, 12, 25)
    private val saturday = LocalDate(2026, 12, 26)

    @Test
    fun `the key of a trip does not have its service`() {
        val renfe = renfe(tripId = "", stopId = "", time = 0)

        assertEquals("1075644C2", renfe.tripKey("1058V75644C2"))
        assertEquals(renfe.tripKey("1058V75037C8a"), renfe.tripKey("1059S75037C8a"))
        assertNotEquals(renfe.tripKey("1058V75644C2"), renfe.tripKey("4058V75644C2"))
        assertEquals("OTHER", renfe.tripKey("OTHER"))
    }

    @Test
    fun `after midnight, a train that started the day before is found`() {
        // 00:35 on Saturday. In the timetable, 24:30 on Friday.
        val renfe = renfe("1059S75644C2", stopId = "70103", time = 1798241700)

        assertEquals(
            listOf(5.minutes, null),
            delays(renfe, "70103", "24:30:00", friday to "1058V75644C2", saturday to "1059S75644C2"),
        )
    }

    @Test
    fun `a time of the next day is moved to today`() {
        // 00:36 on Sunday. In the timetable, 0:34 on Saturday.
        val renfe = renfe("1059S19945C1", stopId = "18001", time = 1798328160)

        assertEquals(listOf(2.minutes), delays(renfe, "18001", "0:34:00", saturday to "1059S19945C1"))
    }

    private fun renfe(tripId: String, stopId: String, time: Long) = RenfeTripUpdates(
        GtfsRtClient {
            """
            {"header":{"timestamp":"1798241499"},"entity":[{"id":"1","tripUpdate":{"trip":{"tripId":"$tripId"},
            "stopTimeUpdate":[{"arrival":{"time":"$time"},"stopId":"$stopId"}]}}]}
            """
        },
    )

    /** The delays of a stop where each trip arrives and leaves at [time]. */
    private fun delays(
        renfe: RenfeTripUpdates,
        stopId: String,
        time: String,
        vararg trips: Pair<LocalDate, String>,
    ): List<Duration?> {
        val stopTime = checkNotNull(GtfsTime.parse(time))
        val stops = listOf(GtfsStopTime(stopId, 1, stopTime, stopTime, isPickupAllowed = true))
        val tripTimes = trips.associate { (_, id) -> id to GtfsTripTimes(id, stops) }
        val timetable = LiveTimetable(tripTimes, emptyMap(), emptyMap())
        val scheduled = trips.map { (day, id) -> departure(id, day, stopTime.on(day, madrid)) }
        return TripUpdateMatcher(renfe.load(), timetable, madrid, renfe::tripKey)
            .match(stopId, scheduled)
            .map { it.delay }
    }

    private fun departure(tripId: String, day: LocalDate, time: Instant) = ScheduledDeparture(
        tripId = tripId,
        serviceDay = day,
        route = Route(TransportMode.CERCANIAS, "R1", "C2", longName = null, colour = null, textColour = null),
        destination = null,
        directionId = null,
        stopSequence = 1,
        time = time,
    )
}
