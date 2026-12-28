package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.GeoArea
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.feeds.TransitFeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
class TransitRepositoriesTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val feeds = FeedStatusRepository(database.feedDao(), clock)
    private val stops = StopRepository(database.timetableDao(), feeds)
    private val routes = RouteRepository(database.timetableDao(), feeds)
    private val departures = DepartureRepository(database.timetableDao(), feeds)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `before the first download there is nothing, and that is not stale`() = runBlocking {
        val result = stops.stops(TransportMode.CERCANIAS).first()

        assertEquals(emptyList<Any>(), result.value)
        assertNull(result.status.updatedAt)
        assertFalse(result.status.isStale)
    }

    @Test
    fun `gives the stops and routes of a mode`() = runBlocking {
        database.import()

        assertEquals(
            listOf("Atocha", "Chamartín", "Recoletos"),
            stops.stops(TransportMode.CERCANIAS).first().value.map { it.name },
        )
        assertEquals("Atocha", stops.stop(TransportMode.CERCANIAS, "18000").first().value?.name)
        assertNull(stops.stop(TransportMode.EMT_BUS, "18000").first().value)
        assertEquals(listOf(route), routes.routes(TransportMode.CERCANIAS).first().value)
    }

    @Test
    fun `gives the modes that say which stops are accessible`() = runBlocking {
        // This one says nothing.
        database.import()
        assertEquals(emptyList<TransportMode>(), stops.accessibleModes().first())

        database.import(testTables + accessibleStops("18000"), TransitFeed.EMT_BUS)
        assertEquals(listOf(TransportMode.EMT_BUS), stops.accessibleModes().first())

        // Now it says that none of them is.
        database.import(testTables + accessibleStops(), TransitFeed.EMT_BUS)
        assertEquals(emptyList<TransportMode>(), stops.accessibleModes().first())
    }

    @Test
    fun `the modes of an area are those with stops near it, and those that were not downloaded`() = runBlocking {
        val valencia = GeoArea(south = 39.45, west = -0.40, north = 39.49, east = -0.35)
        // Without stops, but 10 km away from Atocha.
        val getafe = GeoArea(south = 40.30, west = -3.74, north = 40.31, east = -3.73)
        assertEquals(TransportMode.entries, stops.modesNear(valencia).first())

        database.import()

        assertEquals(TransportMode.entries, stops.modesNear(getafe).first())
        assertEquals(TransportMode.entries - TransportMode.CERCANIAS, stops.modesNear(valencia).first())
    }

    @Test
    fun `gives the routes that can be taken at a stop`() = runBlocking {
        database.import()

        assertEquals(listOf(route), routes.routesAt(StopRef(TransportMode.CERCANIAS, "18001")).first())
        // Every trip ends there.
        assertEquals(emptyList<Route>(), routes.routesAt(StopRef(TransportMode.CERCANIAS, "17000")).first())
        assertEquals(emptyList<Route>(), routes.routesAt(StopRef(TransportMode.EMT_BUS, "18001")).first())
    }

    @Test
    fun `gives every stop of a route, also the last one`() = runBlocking {
        database.import()

        assertEquals(
            mapOf("10T1" to setOf("18000", "18001", "17000")),
            routes.stopsOfRoutes(TransportMode.CERCANIAS).first(),
        )
        assertEquals(emptyMap<String, Any>(), routes.stopsOfRoutes(TransportMode.EMT_BUS).first())
    }

    @Test
    fun `gives the departures of the next hours, in order`() = runBlocking {
        database.import()

        assertEquals(
            listOf(
                ScheduledDeparture(
                    tripId = "DAY1",
                    serviceDay = LocalDate(2026, 12, 24),
                    route = route,
                    destination = "Chamartín",
                    directionId = 0,
                    stopSequence = 2,
                    time = Instant.parse("2026-12-24T11:15:00Z"),
                ),
            ),
            departures.departures(TransportMode.CERCANIAS, "18001", clock.now, 1.hours).first().value,
        )
        assertEquals(listOf("DAY1", "DAY2", "NIGHT"), departuresFrom("18001", clock.now, 14.hours))
    }

    @Test
    fun `the last stop of a trip has no departures`() = runBlocking {
        database.import()

        assertEquals(emptyList<String>(), departuresFrom("17000", clock.now, 1.days))
    }

    @Test
    fun `after midnight it still gives the trips of the day before`() = runBlocking {
        database.import()
        // 00:00 in Madrid, on Christmas Day.
        val midnight = Instant.parse("2026-12-24T23:00:00Z")

        val departure = departures.departures(TransportMode.CERCANIAS, "18001", midnight, 30.minutes).first().value
            .single()

        assertEquals("NIGHT", departure.tripId)
        assertEquals("Chamartín por Sol", departure.destination)
        assertEquals(LocalDate(2026, 12, 24), departure.serviceDay)
        assertEquals(Instant.parse("2026-12-24T23:06:00Z"), departure.time)
    }

    @Test
    fun `the exceptions of the calendar apply`() = runBlocking {
        database.import()

        // Christmas Day is a Friday, and the next day is a Saturday.
        assertEquals(listOf("HOLIDAY"), departuresFrom("18000", clock.now + 1.days, 6.hours))
        assertEquals(emptyList<String>(), departuresFrom("18000", clock.now + 2.days, 6.hours))
        assertEquals(listOf("DAY1", "DAY2"), departuresFrom("18000", clock.now + 4.days, 6.hours))
    }

    @Test
    fun `data becomes stale when it is old and when its timetable ends`() = runBlocking {
        database.import()
        assertFalse(isStale())

        clock.now += 3.days
        assertFalse(isStale())
        clock.now += 1.hours
        assertTrue(isStale())

        clock.now = Instant.parse("2027-01-22T11:00:00Z")
        database.feedDao().markCurrent(TransportMode.CERCANIAS, clock.now.toEpochMilliseconds())
        assertTrue(isStale())
    }

    private suspend fun isStale() = stops.stops(TransportMode.CERCANIAS).first().status.isStale

    private suspend fun departuresFrom(stopId: String, from: Instant, duration: kotlin.time.Duration) =
        departures.departures(TransportMode.CERCANIAS, stopId, from, duration).first().value.map { it.tripId }

    private val route = Route(
        mode = TransportMode.CERCANIAS,
        id = "10T1",
        shortName = "C1",
        longName = "Atocha - Chamartín",
        colour = 0x75B6E0,
        textColour = 0xFFFFFF,
    )
}
