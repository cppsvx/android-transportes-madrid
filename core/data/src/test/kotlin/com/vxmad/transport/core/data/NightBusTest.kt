package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.feeds.TransitFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * A night line and a line of the day at Cibeles, with the services of EMT: LA from Monday to Friday,
 * LJ from Monday to Thursday, VV on Fridays and FE on Sundays and holidays. As in its feed, on
 * holidays FE is added and only LA is removed.
 */
private val nightTables = mapOf(
    "routes.txt" to """
        route_id,route_short_name,route_long_name,route_type
        027,27,Embajadores - Plaza Castilla,3
        501,N1,Cibeles - Sanchinarro,3
    """,
    "trips.txt" to """
        route_id,service_id,trip_id,direction_id
        027,LA,DAY,0
        027,LA,LAST,0
        501,LJ,LJ2340,0
        501,LJ,LJ2435,0
        501,LJ,LJ2945,0
        501,VV,VV2440,0
        501,FE,FE2450,0
        501,FE,FE0050,0
    """,
    "stop_times.txt" to listOf(
        "DAY" to "12:00:00",
        "LAST" to "24:10:00",
        "LJ2340" to "23:40:00",
        "LJ2435" to "24:35:00",
        "LJ2945" to "29:45:00",
        "VV2440" to "24:40:00",
        "FE2450" to "24:50:00",
        // The other way of writing a trip after midnight, in the service of the new day.
        "FE0050" to "00:55:00",
    ).joinToString("\n", prefix = "trip_id,arrival_time,departure_time,stop_id,stop_sequence\n") { (trip, time) ->
        val hour = time.substringBefore(':').toInt()
        "$trip,$time,$time,72,1\n$trip,${hour + 1}:00:00,${hour + 1}:00:00,99,2"
    },
    "stops.txt" to """
        stop_id,stop_name,stop_lat,stop_lon
        72,Cibeles,40.4195,-3.6931
        99,Sanchinarro,40.4930,-3.6600
    """,
    "calendar.txt" to """
        service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date
        LA,1,1,1,1,1,0,0,20261224,20271231
        LJ,1,1,1,1,0,0,0,20261224,20271231
        VV,0,0,0,0,1,0,0,20261224,20271231
        FE,0,0,0,0,0,0,1,20261224,20271231
    """,
    "calendar_dates.txt" to """
        service_id,date,exception_type
        LA,20261225,2
        FE,20261225,1
    """,
).mapValues { (_, text) -> text.trimIndent() }

@RunWith(RobolectricTestRunner::class)
class NightBusTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val feeds = FeedStatusRepository(database.feedDao(), clock)
    private val timetable = DepartureRepository(database.timetableDao(), feeds)
    private val routes = RouteRepository(database.timetableDao(), feeds)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `at half past midnight the next bus is the night one of the day before`() = runBlocking {
        database.import(nightTables, TransitFeed.EMT_BUS)
        // 00:30 on Wednesday 30, still in the service of Tuesday.
        clock.now = Instant.parse("2026-12-29T23:30:00Z")
        val live = LiveDepartureRepository(timetable, sources = emptyList(), clock = clock)

        val result = live.departures(TransportMode.EMT_BUS, "72", 2.hours).first().value

        assertEquals(RealTimeState.UNSUPPORTED, result.realTime)
        val departure = result.departures.single()
        assertEquals("LJ2435", departure.tripId)
        assertEquals("N1", departure.route?.shortName)
        assertEquals(true, departure.route?.isNight)
        assertEquals(clock.now + 5.minutes, departure.time)
    }

    @Test
    fun `before midnight it gives the night buses of both sides of it`() = runBlocking {
        database.import(nightTables, TransitFeed.EMT_BUS)
        // 23:30 on Tuesday 29.
        val evening = Instant.parse("2026-12-29T22:30:00Z")

        assertEquals(listOf("LJ2340", "LAST", "LJ2435"), departuresFrom(evening))
    }

    @Test
    fun `a trip that belongs to the new day is there too`() = runBlocking {
        database.import(nightTables, TransitFeed.EMT_BUS)
        // 00:30 on Sunday 27: the buses of Saturday do not run, and those of Sunday begin.
        val sunday = Instant.parse("2026-12-26T23:30:00Z")

        assertEquals(listOf("FE0050"), departuresFrom(sunday))
        assertEquals(listOf("FE2450"), departuresFrom(sunday + 1.days))
    }

    @Test
    fun `the night of a holiday has only its own buses`() = runBlocking {
        database.import(nightTables, TransitFeed.EMT_BUS)
        // 00:30 on Saturday 26, after Christmas Day, which was a Friday.
        val christmasNight = Instant.parse("2026-12-25T23:30:00Z")

        assertEquals(listOf("FE2450"), departuresFrom(christmasNight))
        assertEquals(listOf("VV2440"), departuresFrom(christmasNight + 7.days))
    }

    @Test
    fun `only the night line is marked, also in its own screen`() = runBlocking {
        database.import(nightTables, TransitFeed.EMT_BUS)
        val expected = mapOf("27" to false, "N1" to true)

        assertEquals(
            expected,
            routes.routes(TransportMode.EMT_BUS).first().value.associate { it.shortName to it.isNight },
        )
        assertEquals(
            expected,
            routes.routesAt(StopRef(TransportMode.EMT_BUS, "72")).first().associate { it.shortName to it.isNight },
        )
        val lines = LineRepository(
            dao = database.lineDao(),
            feeds = feeds,
            clock = clock,
            dispatcher = Dispatchers.IO,
            nightLines = NightLines(database.timetableDao()),
        )
        val line = lines.line(RouteRef(TransportMode.EMT_BUS, "501")) { it }.first().value
        assertTrue(checkNotNull(line).route.isNight)
    }

    @Test
    fun `a new timetable is read again`() = runBlocking {
        database.import(nightTables, TransitFeed.EMT_BUS)
        assertEquals(listOf("N1"), nightNames())

        val times = nightTables.getValue("stop_times.txt").replace("23:40:00", "14:40:00")
        database.import(nightTables + ("stop_times.txt" to times), TransitFeed.EMT_BUS)

        assertEquals(emptyList<String>(), nightNames())
    }

    private suspend fun nightNames() =
        routes.routes(TransportMode.EMT_BUS).first().value.filter { it.isNight }.map { it.shortName }

    private suspend fun departuresFrom(time: Instant) =
        timetable.departures(TransportMode.EMT_BUS, "72", time, 2.hours).first().value.map { it.tripId }
}
