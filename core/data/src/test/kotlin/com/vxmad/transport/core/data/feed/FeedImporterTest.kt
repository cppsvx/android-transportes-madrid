package com.vxmad.transport.core.data.feed

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.gtfsFiles
import com.vxmad.transport.core.data.import
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.data.testTables
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.UnusableFeedException
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.gtfs.GtfsException
import com.vxmad.transport.core.network.gtfs.GtfsFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
class FeedImporterTest {
    private val database = inMemoryDatabase()
    private val allTables =
        listOf("routes", "stops", "services", "service_exceptions", "pattern_stops", "trips", "shapes", "snapshots")

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `saves only the routes of Madrid, and each pattern once`() = runBlocking {
        database.import()

        val routes = database.timetableDao().observeRoutes(TransportMode.CERCANIAS).first()
        assertEquals(listOf("10T1"), routes.map { it.routeId })
        assertEquals(
            // The four trips have two patterns: the night one is slower.
            mapOf(
                "routes" to 1,
                "stops" to 3,
                "services" to 2,
                "service_exceptions" to 2,
                "pattern_stops" to 6,
                "trips" to 4,
                "shapes" to 1,
                "snapshots" to 1,
            ),
            countRows(),
        )
    }

    @Test
    fun `a new import replaces the previous one`() = runBlocking {
        database.import()
        val before = countRows()

        database.import(testTables.changed("stops.txt", "Recoletos", "Sol"))

        assertEquals(before, countRows())
        assertEquals(listOf("Atocha", "Chamartín", "Sol"), stopNames())
    }

    @Test
    fun `the feeds do not touch each other`() = runBlocking {
        database.import(feed = TransitFeed.CERCANIAS)
        database.import(feed = TransitFeed.EMT_BUS)
        database.import(feed = TransitFeed.CERCANIAS)

        assertEquals(3, database.timetableDao().observeStops(TransportMode.CERCANIAS).first().size)
        assertEquals(4, database.timetableDao().observeStops(TransportMode.EMT_BUS).first().size)
    }

    @Test
    fun `a feed that cannot be used leaves the previous data`() = runBlocking {
        database.import()
        val before = countRows()
        val badFeeds = mapOf(
            "without stops" to testTables - "stops.txt",
            "without trips" to testTables + ("trips.txt" to "route_id,service_id,trip_id"),
            "malformed" to testTables.changed("stops.txt", "40.4721", "norte"),
            "expired" to testTables.changed("calendar.txt", "20270121", "20261223") - "calendar_dates.txt",
        )

        badFeeds.forEach { (name, tables) ->
            val error = runCatching { database.import(tables) }.exceptionOrNull()
            assertEquals(name, true, error is UnusableFeedException || error is GtfsException)
            assertEquals(name, before, countRows())
            assertEquals(name, listOf("Atocha", "Chamartín", "Recoletos"), stopNames())
        }
    }

    @Test
    fun `an import that is cancelled leaves the previous data, and the next one cleans up`() = runBlocking {
        database.import()
        val before = countRows()
        val importer = FeedImporter(database, TestClock(), Dispatchers.IO)

        val job = launch {
            val files = GtfsFiles { table ->
                // By then the trips are already saved.
                if (table == "calendar.txt") this@launch.cancel()
                gtfsFiles(testTables).open(table)
            }
            importer.import(TransitFeed.CERCANIAS, files, FileVersion(null, null))
        }
        job.join()

        assertEquals(true, job.isCancelled)
        assertEquals(3, database.timetableDao().observeStops(TransportMode.CERCANIAS).first().size)
        assertEquals(2, countRows()["snapshots"])

        database.import()
        assertEquals(before, countRows())
    }

    @Test
    fun `frequencies are expanded only in the feeds that need it`() = runBlocking {
        val frequencies = """
            trip_id,start_time,end_time,headway_secs
            DAY1,12:00:00,13:00:00,1200
        """.trimIndent()
        val tables = testTables + ("frequencies.txt" to frequencies)

        database.import(tables, TransitFeed.INTERURBAN_BUS)
        assertEquals(listOf("12:00", "12:20", "12:40"), startTimes("DAY1"))

        database.import(tables, TransitFeed.EMT_BUS)
        assertEquals(listOf("12:00", "12:10", "12:20", "12:40"), startTimes("DAY1"))
    }

    @Test
    fun `the state of the feed is saved`() = runBlocking {
        database.import()

        val feed = checkNotNull(database.feedDao().find(TransportMode.CERCANIAS))
        assertEquals(Instant.parse("2026-12-24T11:00:00Z").toEpochMilliseconds(), feed.updatedAt)
        assertEquals("v1", feed.etag)
    }

    private fun Map<String, String>.changed(table: String, old: String, new: String) =
        this + (table to getValue(table).replace(old, new))

    private suspend fun stopNames() =
        database.timetableDao().observeStops(TransportMode.CERCANIAS).first().map { it.name }

    private fun countRows(): Map<String, Int> = allTables.associateWith { table ->
        database.query("SELECT COUNT(*) FROM $table", null).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }
    }

    /** Of both feeds together. */
    private fun startTimes(tripId: String): List<String> =
        database.query("SELECT startTime FROM trips WHERE tripId = ? ORDER BY startTime", arrayOf(tripId)).use {
            buildList {
                while (it.moveToNext()) add("%02d:%02d".format(it.getInt(0) / 3600, it.getInt(0) / 60 % 60))
            }
        }
}
