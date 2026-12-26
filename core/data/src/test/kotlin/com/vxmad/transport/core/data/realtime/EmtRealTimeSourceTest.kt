package com.vxmad.transport.core.data.realtime

import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.import
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.emt.EmtArrival
import com.vxmad.transport.core.network.emt.EmtArrivals
import com.vxmad.transport.core.network.emt.EmtProxyClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** It is 12:00. DAY1 leaves stop 18001 at 12:15 and DAY2 at 13:15, both to Chamartín. */
@RunWith(RobolectricTestRunner::class)
class EmtRealTimeSourceTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val urls = mutableListOf<String>()

    /** What the fake proxy answers. Null if there is no connection. */
    private var answer: EmtArrivals? = answerWith(EmtArrival("C1", "CHAMARTIN", clock.now + 18.minutes))
    private val source = EmtRealTimeSource(
        client = EmtProxyClient(
            fetcher = {
                urls += it
                answer?.encode() ?: throw IOException("No connection")
            },
            baseUrl = "https://example.org",
        ),
        dao = database.timetableDao(),
        clock = clock,
        dispatcher = Dispatchers.IO,
    )

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `the timetable has the buses that EMT expects`() = runBlocking {
        val result = departures()

        assertEquals(RealTimeState.LIVE, result.realTime)
        assertEquals(listOf("DAY1" to 3.minutes, "DAY2" to null), result.departures.map { it.tripId to it.delay })
        assertEquals(listOf("https://example.org/v1/stops/18001/arrivals"), urls)
    }

    @Test
    fun `an added bus has the line of the timetable`() = runBlocking {
        answer = answerWith(EmtArrival("C1", "SOL", clock.now + 40.minutes))

        assertEquals("C1", departures().departures.first { it.scheduled == null }.route?.shortName)
    }

    @Test
    fun `without the proxy, or with an old answer, it falls back to the timetable`() = runBlocking {
        val previous = answer
        answer = null
        assertEquals(RealTimeState.UNAVAILABLE, departures().realTime)

        answer = previous?.copy(updatedAt = clock.now - 3.minutes)
        val old = departures()
        assertEquals(RealTimeState.UNAVAILABLE, old.realTime)
        assertEquals(listOf("DAY1" to null, "DAY2" to null), old.departures.map { it.tripId to it.predicted })
    }

    private suspend fun departures(): LiveDepartures {
        database.import(feed = TransitFeed.EMT_BUS)
        val timetable = DepartureRepository(database.timetableDao(), FeedStatusRepository(database.feedDao(), clock))
        return LiveDepartureRepository(timetable, listOf(source), clock)
            .departures(TransportMode.EMT_BUS, "18001", 2.hours)
            .first { it.value.realTime != RealTimeState.LOADING }.value
    }

    private fun answerWith(arrival: EmtArrival) =
        EmtArrivals(clock.now, listOf(arrival), "Powered by EMT de Madrid", "https://www.emtmadrid.es")
}
