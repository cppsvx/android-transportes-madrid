package com.vxmad.transport.core.data.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.JourneyAnswer
import com.vxmad.transport.core.common.planner.JourneyPreference
import com.vxmad.transport.core.common.planner.JourneyQuery
import com.vxmad.transport.core.common.planner.TripRef
import com.vxmad.transport.core.data.NightLines
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.accessibleStops
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.data.import
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.data.testTables
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.crtm.MetroItinerary
import com.vxmad.transport.core.network.crtm.MetroNetwork
import com.vxmad.transport.core.network.crtm.MetroStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Instant

private val atocha = GeoPoint(40.4065, -3.6909)
private val chamartin = GeoPoint(40.4721, -3.6825)

/** 2 km to the east of Chamartín, and then 3 km more. */
private val pinar = GeoPoint(40.4721, -3.6589)
private val hortaleza = GeoPoint(40.4721, -3.6236)

@RunWith(RobolectricTestRunner::class)
class TimetableJourneyPlannerTest {
    private val database = inMemoryDatabase()
    private val planner = TimetableJourneyPlanner(database, NightLines(database.timetableDao()), Dispatchers.IO)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `without data it says so`() = runBlocking {
        assertEquals(JourneyAnswer.NoTimetables, planner.plan(query(atocha, chamartin, "2026-12-24T10:00:00Z")))
    }

    @Test
    fun `a ride has its line, its trip and its stops with their times`() = runBlocking {
        database.import()

        val ride = plan(query(atocha, chamartin, "2026-12-24T10:00:00Z")).first().legs.single() as ItineraryLeg.Ride

        assertEquals("C1", ride.route.shortName)
        assertEquals(TransportMode.CERCANIAS, ride.route.mode)
        assertEquals("Chamartín", ride.destination)
        assertEquals(TripRef("DAY1", LocalDate(2026, 12, 24)), ride.trip)
        assertEquals(listOf("Atocha", "Recoletos", "Chamartín"), ride.calls.map { it.stop.name })
        assertEquals(listOf(1, 2, 3), ride.calls.map { it.sequence })
        assertEquals(Instant.parse("2026-12-24T11:10:00Z"), ride.start)
        assertEquals(Instant.parse("2026-12-24T11:14:00Z"), ride.calls[1].arrival)
        assertEquals(Instant.parse("2026-12-24T11:15:00Z"), ride.calls[1].departure)
        assertEquals(Instant.parse("2026-12-24T11:25:00Z"), ride.end)
    }

    @Test
    fun `for an arrival, the best one leaves last`() = runBlocking {
        database.import()

        val query = query(atocha, chamartin, "2026-12-24T12:30:00Z").copy(isArrival = true)

        assertEquals("DAY2", plan(query).first().rides.single().trip?.tripId)
        assertEquals("DAY1", plan(query.copy(time = Instant.parse("2026-12-24T12:00:00Z"))).first().trip())
    }

    @Test
    fun `a trip after midnight belongs to the day before`() = runBlocking {
        database.import()

        val ride = plan(query(GeoPoint(40.4234, -3.6911), chamartin, "2026-12-24T23:00:00Z")).first().rides.single()

        assertEquals(TripRef("NIGHT", LocalDate(2026, 12, 24)), ride.trip)
        assertEquals("Chamartín por Sol", ride.destination)
        assertEquals(Instant.parse("2026-12-24T23:06:00Z"), ride.start)
    }

    @Test
    fun `it changes to Metro, whose times are estimated`() = runBlocking {
        database.import()
        importMetro()

        val journey = plan(query(atocha, hortaleza, "2026-12-24T10:00:00Z")).first()

        assertEquals(listOf(TransportMode.CERCANIAS, TransportMode.METRO), journey.rides.map { it.route.mode })
        assertEquals(1, journey.changes)
        val metro = journey.rides.last()
        assertTrue(metro.isEstimated)
        assertNull(metro.calls.first().sequence)
        assertEquals(listOf("Chamartín", "Pinar", "Hortaleza"), metro.calls.map { it.stop.name })
    }

    @Test
    fun `if nothing fits the preference, it gives the other journeys`() = runBlocking {
        database.import()
        // 530 metres from Atocha, which is more than people who do not want to walk accept.
        val from = GeoPoint(40.4018, -3.6909)

        val journeys = JourneyPreference.entries.map { preference ->
            plan(query(from, chamartin, "2026-12-24T10:00:00Z").copy(preference = preference)).first().trip()
        }

        assertEquals(listOf("DAY1", "DAY1", "DAY1"), journeys)
    }

    @Test
    fun `without steps, it uses only the stops that the operator says`() = runBlocking {
        val query = query(atocha, chamartin, "2026-12-24T10:00:00Z").copy(isStepFree = true)

        // It says nothing of any stop.
        database.import()
        assertTrue(plan(query).isEmpty())

        database.import(testTables + accessibleStops("18000", "17000"))
        assertEquals("DAY1", plan(query).first().trip())

        // There is no other journey, whatever they prefer.
        database.import(testTables + accessibleStops("18000", "18001"))
        JourneyPreference.entries.forEach { assertTrue("$it", plan(query.copy(preference = it)).isEmpty()) }
        assertEquals("DAY1", plan(query.copy(isStepFree = false)).first().trip())
    }

    @Test
    fun `without a way to go, there are no journeys`() = runBlocking {
        database.import()

        assertTrue(plan(query(chamartin, atocha, "2026-12-24T10:00:00Z")).isEmpty())
    }

    private fun Itinerary.trip() = rides.single().trip?.tripId

    private suspend fun plan(query: JourneyQuery) = (planner.plan(query) as JourneyAnswer.Found).itineraries

    private fun query(from: GeoPoint, to: GeoPoint, time: String) = JourneyQuery(from, to, Instant.parse(time))

    private suspend fun importMetro() {
        fun station(id: String, name: String, place: GeoPoint) = MetroStation(id, id, name, null, place, null)
        val network = MetroNetwork(
            stations = listOf(
                station("1", "Chamartín", chamartin),
                station("2", "Pinar", pinar),
                station("3", "Hortaleza", hortaleza),
            ),
            itineraries = listOf(MetroItinerary(1, "4", 0, listOf("1", "2", "3"), listOf(chamartin, hortaleza))),
            version = "v1",
        )
        FeedImporter(database, TestClock(), Dispatchers.IO).importNetwork(TransitFeed.METRO, network)
    }
}
