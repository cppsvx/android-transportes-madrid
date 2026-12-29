package com.vxmad.transport.core.data.feed

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.Line
import com.vxmad.transport.core.data.LineRepository
import com.vxmad.transport.core.data.NightLines
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.UnusableFeedException
import com.vxmad.transport.core.network.crtm.MetroItinerary
import com.vxmad.transport.core.network.crtm.MetroNetwork
import com.vxmad.transport.core.network.crtm.MetroStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.days

private val path = listOf(GeoPoint(40.4, -3.7), GeoPoint(40.5, -3.6))

@RunWith(RobolectricTestRunner::class)
class MetroImportTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val statuses = FeedStatusRepository(database.feedDao(), clock)
    private val lines =
        LineRepository(database.lineDao(), statuses, clock, Dispatchers.IO, NightLines(database.timetableDao()))

    private val stations = listOf(
        station("4_12", "12", "Sol", isAccessible = true),
        station("4_35", "12", "Sol", isAccessible = true),
        // They share the complex, but people know them by different names.
        station("4_50", "50", "Noviciado"),
        station("4_51", "50", "Plaza de España", isAccessible = true),
        station("4_52", "50", "Plaza de España", isAccessible = false),
        station("4_60", "60", "Laguna"),
        station("4_99", "99", "Without lines"),
    )
    private val network = MetroNetwork(
        stations = stations,
        itineraries = listOf(
            itinerary(1, "10", 0, "4_12", "4_51"),
            itinerary(2, "10", 0, "4_52", "4_50"),
            itinerary(3, "10", 1, "4_51", "4_12"),
            itinerary(4, "10", 1, "4_50", "4_52"),
            itinerary(5, "R", 0, "4_12", "4_60").copy(path = null),
            itinerary(6, "6", 0, "4_60", "4_35", "4_50", "4_60"),
            itinerary(7, "6", 1, "4_60", "4_50", "4_35", "4_60"),
        ),
        version = "v1",
    )

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `saves the lines in order, with their ends`() = runBlocking {
        import()

        assertEquals(
            listOf("6" to "Circular", "10" to "Sol - Noviciado", "R" to "Sol - Laguna"),
            database.timetableDao().observeRoutes(TransportMode.METRO).first().map { it.shortName to it.longName },
        )
    }

    @Test
    fun `a station of several lines is one stop`() = runBlocking {
        import()

        val stops = database.timetableDao().observeStops(TransportMode.METRO).first()

        assertEquals(
            mapOf("4_12" to "Sol", "4_50" to "Noviciado", "4_51" to "Plaza de España", "4_60" to "Laguna"),
            stops.associate { it.stopId to it.name },
        )
        val access = stops.associate { it.name to it.isWheelchairAccessible }
        assertEquals(true, access["Sol"])
        // Only in one of its lines.
        assertNull(access.getValue("Plaza de España"))
    }

    @Test
    fun `the light metro goes after Metro, and shares its stations without changing their identifier`() = runBlocking {
        val ofLightMetro = listOf(station("10_1", "12", "Sol"), station("10_2", "ML2", "Fuente de la Mora"))
        import(
            network.copy(
                stations = stations + ofLightMetro.map { it.copy(isLightMetro = true) },
                itineraries = network.itineraries + itinerary(8, "ML1", 0, "10_1", "10_2"),
            ),
        )

        assertEquals(
            listOf("6", "10", "R", "ML1"),
            database.timetableDao().observeRoutes(TransportMode.METRO).first().map { it.shortName },
        )
        assertEquals(listOf("4_12", "10_2"), line("ML1").directions.single().branches.single().stopIds)
    }

    @Test
    fun `a line where passengers change trains has both parts in each direction`() = runBlocking {
        import()

        val line = line("10")

        assertEquals(2, line.directions.size)
        assertEquals(
            setOf(listOf("4_12", "4_51"), listOf("4_51", "4_50")),
            line.directions.first().branches.map { it.stopIds }.toSet(),
        )
        assertEquals(path, lines.path(line.directions.first().branches.first()))
        assertNull(lines.path(line("R").directions.single().branches.single()))
    }

    @Test
    fun `a circular line ends where it starts`() = runBlocking {
        import()

        assertEquals(
            listOf(listOf("4_60", "4_12", "4_50", "4_60"), listOf("4_60", "4_50", "4_12", "4_60")),
            line("6").directions.map { it.branches.single().stopIds },
        )
    }

    @Test
    fun `there are no departures, and the status says that nobody publishes them`() = runBlocking {
        import()

        val line = line("10")
        assertTrue(line.timetables(line.directions.first(), "4_12").values.all { it.departures.isEmpty() })
        val status = statuses.status(TransportMode.METRO).first()
        assertFalse(status.hasTimetable)
        assertFalse(status.isStale)
        assertEquals(clock.now, status.updatedAt)
        // It has no last day, but it gets old if nobody checks it.
        clock.now += 4.days
        assertTrue(statuses.status(TransportMode.METRO).first().isStale)
    }

    @Test
    fun `a network that is not complete does not take the place of the good one`() = runBlocking {
        import()

        listOf(
            network.copy(itineraries = emptyList()),
            network.copy(stations = stations.drop(1)),
        ).forEach {
            assertTrue(runCatching { import(it) }.exceptionOrNull() is UnusableFeedException)
        }

        assertEquals(4, database.timetableDao().observeStops(TransportMode.METRO).first().size)
    }

    private suspend fun import(content: MetroNetwork = network) =
        FeedImporter(database, clock, Dispatchers.IO).importNetwork(TransitFeed.METRO, content)

    private suspend fun line(id: String): Line =
        checkNotNull(lines.line(RouteRef(TransportMode.METRO, id)) { it }.first().value)

    private fun station(id: String, complexId: String, name: String, isAccessible: Boolean? = null) =
        MetroStation(id, complexId, name, "CALLE DE $name", path.first(), isAccessible)

    private fun itinerary(id: Int, line: String, direction: Int, vararg stationIds: String) =
        MetroItinerary(id, line, direction, stationIds.toList(), path)
}
