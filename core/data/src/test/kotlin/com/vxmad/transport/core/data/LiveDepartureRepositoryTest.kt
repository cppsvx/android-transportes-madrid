package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.realtime.GtfsRealTimeSource
import com.vxmad.transport.core.data.realtime.RealTimeAnswer
import com.vxmad.transport.core.data.realtime.RealTimeSource
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.gtfsrt.GtfsRtClient
import com.vxmad.transport.core.network.gtfsrt.TripUpdateFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.concurrent.CountDownLatch
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** It is 12:00. DAY1 leaves Atocha (18000) at 12:10 and Recoletos (18001) at 12:15, where it arrives at 12:14. */
@RunWith(RobolectricTestRunner::class)
class LiveDepartureRepositoryTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()

    /** The trips of the fake server. Null if there is no connection. */
    private var trips: String? = ""
    private var feedTime: Instant? = null
    private var requestCount = 0
    private val client = GtfsRtClient {
        requestCount++
        val entities = trips ?: throw IOException("No connection")
        """{"header":{"timestamp":"${(feedTime ?: clock.now).epochSeconds}"},"entity":[$entities]}"""
    }
    private val source = GtfsRealTimeSource(
        mode = TransportMode.CERCANIAS,
        updates = object : TripUpdateFeed {
            override fun load() = client.tripUpdates("https://example.com")
        },
        dao = database.timetableDao(),
        clock = clock,
        dispatcher = Dispatchers.IO,
    )
    private val timetable =
        DepartureRepository(database.timetableDao(), FeedStatusRepository(database.feedDao(), clock))
    private val repository = LiveDepartureRepository(
        timetable = timetable,
        sources = listOf(source),
        clock = clock,
        refreshInterval = 10.milliseconds,
    )

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `gives the timetable at once, and then real time`() = runBlocking {
        database.import()
        trips = arrival("DAY1", stopId = "18001", time = "2026-12-24T11:17:00Z")

        val (first, second) = departures("18001").take(2).toList()

        assertEquals(RealTimeState.LOADING, first.realTime)
        assertNull(first.departures.first().predicted)
        assertEquals(RealTimeState.LIVE, second.realTime)
        assertEquals(listOf(3.minutes, null), second.departures.map { it.delay })
        assertEquals(Instant.parse("2026-12-24T11:18:00Z"), second.departures.first().time)
    }

    @Test
    fun `a late train is still there after its time, and one that has left is not`() = runBlocking {
        database.import()
        trips = arrival("DAY1", stopId = "18001", time = "2026-12-24T11:34:00Z")
        clock.now = Instant.parse("2026-12-24T11:30:00Z")
        assertEquals(listOf("DAY1", "DAY2"), live("18001").departures.map { it.tripId })

        trips = ""
        clock.now += 1.minutes
        assertEquals(listOf("DAY2"), live("18001").departures.map { it.tripId })
    }

    @Test
    fun `an added trip has the line and the destination of the timetable`() = runBlocking {
        database.import()
        trips = """
            {"id":"X","tripUpdate":{"trip":{"tripId":"EXTRA","routeId":"10T1","scheduleRelationship":"ADDED"},
            "stopTimeUpdate":[
            {"stopId":"18001","departure":{"time":"${epoch("2026-12-24T11:05:00Z")}"}},
            {"stopId":"17000","arrival":{"time":"${epoch("2026-12-24T11:12:00Z")}"}}]}}
        """

        val added = live("18001").departures.first()

        assertEquals("EXTRA", added.tripId)
        assertEquals("C1", added.route?.shortName)
        assertEquals("Chamartín", added.destination)
    }

    @Test
    fun `without a connection it falls back to the timetable, and recovers`() = runBlocking {
        database.import()
        trips = null
        val states = departures("18001")
            .onEach {
                if (it.realTime == RealTimeState.UNAVAILABLE) trips = ""
                clock.now += 20.seconds
            }
            .take(3).toList()

        assertEquals(
            listOf(RealTimeState.LOADING, RealTimeState.UNAVAILABLE, RealTimeState.LIVE),
            states.map { it.realTime },
        )
        assertEquals(listOf(2, 2, 2), states.map { it.departures.size })
    }

    @Test
    fun `old predictions are not live`() = runBlocking {
        database.import()
        trips = arrival("DAY1", stopId = "18001", time = "2026-12-24T11:17:00Z")
        feedTime = clock.now - 6.minutes

        val result = departures("18001").first { it.realTime != RealTimeState.LOADING }

        assertEquals(RealTimeState.UNAVAILABLE, result.realTime)
        assertEquals(emptyList<LiveDeparture>(), result.departures.filter { it.predicted != null })
    }

    @Test
    fun `the last predictions survive a short loss of connection`() = runBlocking {
        database.import()
        trips = arrival("DAY1", stopId = "18001", time = "2026-12-24T11:17:00Z")
        live("18001")
        trips = null

        val answeredAt = clock.now
        clock.now += 1.minutes
        val live = live("18001")
        assertEquals(3.minutes, live.departures.first().delay)
        assertEquals(answeredAt, live.updatedAt)

        clock.now += 5.minutes
        assertEquals(
            RealTimeState.UNAVAILABLE,
            departures("18001").first { it.realTime != RealTimeState.LOADING }.realTime,
        )
    }

    @Test
    fun `if the source dies, live becomes timetable within the limit`() = runBlocking {
        database.import()
        trips = arrival("DAY1", stopId = "18001", time = "2026-12-24T11:17:00Z")

        val states = departures("18001").onEach { state ->
            // Each value is on the screen until the next one.
            clock.now += 30.seconds
            state.updatedAt?.let {
                trips = null
                assertTrue(clock.now - it <= maxLiveAge)
            }
        }.take(12).toList()

        val (live, others) = states.drop(1).partition { it.realTime == RealTimeState.LIVE }
        assertEquals(6, live.size)
        assertEquals(states.drop(1 + live.size), others)
        assertEquals(setOf(RealTimeState.UNAVAILABLE), others.map { it.realTime }.toSet())
        assertTrue(others.all { it.departures.isNotEmpty() })
        assertTrue(others.flatMap { it.departures }.all { it.predicted == null })
    }

    @Test
    fun `a source that does not answer is not waited for, and recovers`() = runBlocking {
        database.import()
        val server = CountDownLatch(1)
        val hung = object : RealTimeSource {
            override val mode = TransportMode.CERCANIAS

            // It blocks the thread, as a connection does, so it cannot be cancelled.
            override suspend fun liveDepartures(stopId: String, scheduled: List<ScheduledDeparture>) =
                withContext(Dispatchers.IO) {
                    server.await()
                    RealTimeAnswer(emptyList(), clock.now)
                }
        }
        val repository = LiveDepartureRepository(
            timetable = timetable,
            sources = listOf(hung),
            clock = clock,
            refreshInterval = 10.milliseconds,
            answerTimeout = 50.milliseconds,
        )

        val states = withTimeout(10.seconds) {
            repository.departures(TransportMode.CERCANIAS, "18001", 2.hours).map { it.value }
                .onEach { if (it.realTime == RealTimeState.UNAVAILABLE) server.countDown() }
                .transformWhile {
                    emit(it)
                    it.realTime != RealTimeState.LIVE
                }
                .toList()
        }

        assertEquals(listOf(RealTimeState.LOADING, RealTimeState.UNAVAILABLE), states.take(2).map { it.realTime })
        assertEquals(listOf("DAY1", "DAY2"), states[1].departures.map { it.tripId })
        assertEquals(RealTimeState.LIVE, states.last().realTime)
    }

    @Test
    fun `several stops share one request`() = runBlocking {
        database.import()

        live("18000")
        live("18001")
        assertEquals(1, requestCount)

        clock.now += 20.seconds
        live("18000")
        assertEquals(2, requestCount)
    }

    @Test
    fun `a mode without real time gives its timetable`() = runBlocking {
        database.import(feed = TransitFeed.EMT_BUS)

        val result = repository.departures(TransportMode.EMT_BUS, "18001", 2.hours).first().value

        assertEquals(RealTimeState.UNSUPPORTED, result.realTime)
        assertEquals(listOf("DAY1", "DAY2"), result.departures.map { it.tripId })
        assertEquals(0, requestCount)
    }

    private fun departures(stopId: String) =
        repository.departures(TransportMode.CERCANIAS, stopId, 2.hours).map { it.value }

    private suspend fun live(stopId: String): LiveDepartures =
        departures(stopId).first { it.realTime == RealTimeState.LIVE }

    private fun arrival(tripId: String, stopId: String, time: String) = """
        {"id":"TU_$tripId","tripUpdate":{"trip":{"tripId":"$tripId","scheduleRelationship":"SCHEDULED"},
        "stopTimeUpdate":[{"stopId":"$stopId","arrival":{"time":"${epoch(time)}"}}]}}
    """

    private fun epoch(time: String) = Instant.parse(time).epochSeconds
}
