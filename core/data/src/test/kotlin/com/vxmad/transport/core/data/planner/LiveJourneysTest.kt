package com.vxmad.transport.core.data.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.JourneyAnswer
import com.vxmad.transport.core.common.planner.JourneyQuery
import com.vxmad.transport.core.common.planner.LegProblem
import com.vxmad.transport.core.common.planner.LiveItinerary
import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.NightLines
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.import
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.data.realtime.GtfsRealTimeSource
import com.vxmad.transport.core.data.realtime.RealTimeAnswer
import com.vxmad.transport.core.data.realtime.RealTimeSource
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.gtfsrt.GtfsRtClient
import com.vxmad.transport.core.network.gtfsrt.TripUpdateFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** It is 12:00. DAY1 leaves Atocha at 12:10, is in Recoletos from 12:14 to 12:15, and ends in Chamartín at 12:25. */
@RunWith(RobolectricTestRunner::class)
class LiveJourneysTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()

    /** The updates of the fake server. Null if there is no connection. */
    private var updates: String? = ""
    private var requestCount = 0
    private val client = GtfsRtClient {
        requestCount++
        val entities = updates ?: throw IOException("No connection")
        """{"header":{"timestamp":"${clock.now.epochSeconds}"},"entity":[$entities]}"""
    }
    private val trains = GtfsRealTimeSource(
        mode = TransportMode.CERCANIAS,
        updates = object : TripUpdateFeed {
            override fun load() = client.tripUpdates("https://example.com")
        },
        dao = database.timetableDao(),
        clock = clock,
        dispatcher = Dispatchers.IO,
    )

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `a late train arrives late, also at its last stop`() = runBlocking {
        updates = update("""{"stopId":"18001","arrival":{"time":"${epoch("2026-12-24T11:19:00Z")}"}}""")

        val states = follow(planned(), trains).take(2)

        assertEquals(listOf(RealTimeState.LOADING, RealTimeState.LIVE), states.map { it.realTime })
        val ride = states.last().legs.single()
        assertTrue(ride.isLive)
        assertEquals(Instant.parse("2026-12-24T11:25:00Z"), ride.planned.end)
        assertEquals(Instant.parse("2026-12-24T11:30:00Z"), ride.expected.end)
        assertEquals(clock.now, states.last().updatedAt)
    }

    @Test
    fun `the user can already be on the train`() = runBlocking {
        val itinerary = planned()
        clock.now = Instant.parse("2026-12-24T11:20:00Z")
        updates = update("""{"stopId":"17000","arrival":{"time":"${epoch("2026-12-24T11:27:00Z")}"}}""")

        assertEquals(Instant.parse("2026-12-24T11:27:00Z"), follow(itinerary, trains).last().expected.end)
    }

    @Test
    fun `a train can be cancelled`() = runBlocking {
        updates = """{"id":"X","tripUpdate":{"trip":{"tripId":"DAY1","scheduleRelationship":"CANCELED"}}}"""

        assertEquals(LegProblem.CANCELLED, follow(planned(), trains).last().problem)
    }

    @Test
    fun `without a connection there is only the timetable`() = runBlocking {
        updates = null
        val itinerary = planned()

        val live = follow(itinerary, trains).last()

        assertEquals(RealTimeState.UNAVAILABLE, live.realTime)
        assertEquals(itinerary, live.expected)
    }

    @Test
    fun `nobody is asked about a journey of another time`() = runBlocking {
        val itinerary = planned()
        clock.now -= 3.hours

        assertEquals(RealTimeState.UNSUPPORTED, follow(itinerary, trains).first().realTime)
        assertEquals(0, requestCount)
    }

    @Test
    fun `a source of stops compares the whole timetable of each one`() = runBlocking {
        val asked = mutableMapOf<String, List<String>>()
        val buses = object : RealTimeSource {
            override val mode = TransportMode.EMT_BUS

            override suspend fun liveDepartures(stopId: String, scheduled: List<ScheduledDeparture>): RealTimeAnswer {
                asked[stopId] = scheduled.map { it.tripId }
                val late = scheduled.map { LiveDeparture.of(it).copy(predicted = it.time + 4.minutes) }
                return RealTimeAnswer(late, clock.now)
            }
        }

        val live = follow(planned(TransitFeed.EMT_BUS), buses).last()

        assertEquals(setOf("18000", "17000"), asked.keys)
        assertEquals(listOf("DAY1", "DAY2"), asked.getValue("18000"))
        // Nothing leaves from the last stop, so its delay is that of the first one.
        assertEquals(Instant.parse("2026-12-24T11:29:00Z"), live.expected.end)
    }

    /** The first values, until the first one that has asked for the real time. */
    private suspend fun follow(itinerary: Itinerary, source: RealTimeSource): List<LiveItinerary> {
        val timetable =
            DepartureRepository(database.timetableDao(), FeedStatusRepository(database.feedDao(), clock))
        val journeys = LiveJourneys(
            departures = LiveDepartureRepository(timetable, listOf(source), clock),
            clock = clock,
            refreshInterval = 10.milliseconds,
        )
        val first = journeys.follow(itinerary).first()
        if (first.realTime != RealTimeState.LOADING) return listOf(first)
        return journeys.follow(itinerary).take(2).toList()
    }

    private suspend fun planned(feed: TransitFeed = TransitFeed.CERCANIAS): Itinerary {
        database.import(feed = feed)
        val planner = TimetableJourneyPlanner(database, NightLines(database.timetableDao()), Dispatchers.IO)
        val query = JourneyQuery(GeoPoint(40.4065, -3.6909), GeoPoint(40.4721, -3.6825), clock.now)
        val itinerary = (planner.plan(query) as JourneyAnswer.Found).itineraries.first()
        assertEquals("DAY1", (itinerary.legs.single() as ItineraryLeg.Ride).trip?.tripId)
        return itinerary
    }

    private fun update(stop: String) = """
        {"id":"X","tripUpdate":{"trip":{"tripId":"DAY1","scheduleRelationship":"SCHEDULED"},
        "stopTimeUpdate":[$stop]}}
    """

    private fun epoch(time: String) = Instant.parse(time).epochSeconds
}
