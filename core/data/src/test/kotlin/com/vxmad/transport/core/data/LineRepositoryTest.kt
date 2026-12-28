package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.feeds.TransitFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Today is Christmas Eve. */
@RunWith(RobolectricTestRunner::class)
class LineRepositoryTest {
    private val database = inMemoryDatabase()
    private val clock = TestClock()
    private val lines = LineRepository(
        dao = database.lineDao(),
        feeds = FeedStatusRepository(database.feedDao(), clock),
        clock = clock,
        dispatcher = Dispatchers.IO,
        nightLines = NightLines(database.timetableDao()),
    )

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `gives the stops of a line and its timetable for each type of day`() = runBlocking {
        database.import()

        val line = checkNotNull(line("10T1"))
        val direction = line.directions.single()
        val timetables = line.timetables(direction, "18001")

        assertEquals("Atocha - Chamartín", line.route.longName)
        assertEquals(
            listOf("Atocha", "Recoletos", "Chamartín"),
            direction.branches.single().stopIds.map { line.stop(it).name },
        )
        // Not HOLIDAY, which runs only on Christmas Day.
        val weekday = timetables.getValue(DayType.WEEKDAY)
        assertEquals(LocalDate(2026, 12, 24), weekday.day)
        assertEquals(
            listOf(12.hours + 15.minutes, 13.hours + 15.minutes, 24.hours + 6.minutes),
            weekday.departures.map { it.time },
        )
        assertEquals(emptyList<Any>(), timetables.getValue(DayType.SUNDAY).departures)
    }

    @Test
    fun `the routes with the same short name are one line, whichever is opened`() = runBlocking {
        val backTimes = """
            BACK,15:00:00,15:00:00,17000,1
            BACK,15:20:00,15:20:00,18000,2
        """.trimIndent()
        val route = "20T1,C1,Chamartín - Atocha,2,75B6E0,FFFFFF"
        // Without directions, as Renfe publishes them.
        val trips = testTables.getValue("trips.txt").replace(",0,", ",,") + "\n20T1,LAB,BACK,,,"
        val tables = testTables + mapOf(
            "routes.txt" to testTables.getValue("routes.txt") + "\n" + route,
            "trips.txt" to trips,
            "stop_times.txt" to testTables.getValue("stop_times.txt") + "\n" + backTimes,
        )
        database.import(tables, TransitFeed.EMT_BUS)

        listOf("10T1", "20T1").forEach { id ->
            val line = checkNotNull(line(id, TransportMode.EMT_BUS))
            assertNull(line.route.longName)
            assertEquals(
                setOf(listOf("18000", "18001", "17000"), listOf("17000", "18000")),
                line.directions.map { it.branches.single().stopIds }.toSet(),
            )
        }
    }

    @Test
    fun `the lines of two cities with the same name are not one`() = runBlocking {
        fun with(table: String, rows: String) = table to testTables.getValue(table) + "\n" + rows
        database.import(
            testTables + mapOf(
                with("routes.txt", "40T1,C1,València - Gandia,2,75B6E0,FFFFFF"),
                with("trips.txt", "40T1,LAB,VALENCIA,,0,"),
                with("stop_times.txt", "VALENCIA,12:00:00,12:00:00,65000,1\nVALENCIA,13:00:00,13:00:00,69110,2"),
                with("stops.txt", "65000,València Nord,39.4665,-0.3771\n69110,Gandia,38.9689,-0.1797"),
            ),
        )

        val stops = listOf("10T1", "40T1").map { id ->
            checkNotNull(line(id)).directions.single().branches.single().stopIds
        }

        assertEquals(listOf(listOf("18000", "18001", "17000"), listOf("65000", "69110")), stops)
    }

    @Test
    fun `gives the path of a branch, if the operator publishes it`() = runBlocking {
        suspend fun path(mode: TransportMode) =
            lines.path(checkNotNull(line("10T1", mode)).directions.single().branches.single())
        database.import()
        database.import(
            testTables + ("trips.txt" to testTables.getValue("trips.txt").replace(",S1", ",")),
            TransitFeed.EMT_BUS,
        )

        assertEquals(
            listOf(GeoPoint(40.4065, -3.6909), GeoPoint(40.4721, -3.6825)),
            path(TransportMode.CERCANIAS),
        )
        assertNull(path(TransportMode.EMT_BUS))
    }

    @Test
    fun `there is no line before the first download, nor if it is not in the timetable`() = runBlocking {
        assertNull(line("10T1"))

        database.import()

        assertNull(line("OTHER"))
        assertNull(line("10T1", TransportMode.EMT_BUS))
    }

    private suspend fun line(routeId: String, mode: TransportMode = TransportMode.CERCANIAS) =
        lines.line(RouteRef(mode, routeId)) { it }.first().value
}
