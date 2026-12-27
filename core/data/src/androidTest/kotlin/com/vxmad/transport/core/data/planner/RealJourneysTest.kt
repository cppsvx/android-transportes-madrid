package com.vxmad.transport.core.data.planner

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.planner.FoundLeg
import com.vxmad.transport.core.common.planner.JourneySearch
import com.vxmad.transport.core.common.planner.RideSource
import com.vxmad.transport.core.common.planner.SearchRequest
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.data.feed.FeedUpdater
import com.vxmad.transport.core.data.feed.PublishedSnapshots
import com.vxmad.transport.core.data.feed.SNAPSHOTS_URL
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.HttpTextFetcher
import com.vxmad.transport.core.network.crtm.CrtmMetroClient
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.measureTimedValue

private const val TAG = "RealJourneys"
private const val BYTES_PER_MEGABYTE = 1024 * 1024

/** Downloads the timetables of every mode, and measures the planner with them (docs/DECISIONS.md, D17). */
@RunWith(AndroidJUnit4::class)
class RealJourneysTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val databaseFile = File(context.noBackupFilesDir, "real-journeys-test.db")
    private val database = Room.databaseBuilder(context, TransitDatabase::class.java, databaseFile.path).build()

    @After
    fun deleteDatabase() {
        database.close()
        context.deleteDatabase(databaseFile.path)
    }

    @Test
    fun findsJourneysAcrossMadridInTime() = runBlocking {
        download()
        val before = usedMemory()
        val (timetable, loadingTime) = measureTimedValue { checkNotNull(PlannerTimetableLoader(database).load()) }
        val size = "${timetable.network.stops.size} stops, ${timetable.trips.keys.size} trips"
        Log.i(TAG, "Read in $loadingTime, ${usedMemory() - before} MB: $size")

        // Tomorrow at 10:00 in winter, whatever the time is now.
        val today = Clock.System.now().epochSeconds / 86_400
        val time = Instant.fromEpochSeconds((today + 1) * 86_400 + 9 * 3600)
        for (isArrival in listOf(false, true)) {
            trips.forEach { (name, ends) ->
                val from = if (isArrival) time - 10.hours else time
                val (result, searchTime) = measureTimedValue {
                    val runs = timetable.runsBetween(from, from + 10.hours, origin = time)
                    val hours = timetable.openingHours(from, from + 10.hours, origin = time)
                    runs to JourneySearch(timetable.network, runs.runs, hours)
                        .find(SearchRequest(ends.first, ends.second, time = 0, isArrival))
                }
                val runs = result.first
                val journeys = result.second
                Log.i(TAG, "$name (arrival: $isArrival) in $searchTime, ${usedMemory()} MB in use")
                journeys.forEach { journey ->
                    Log.i(TAG, "  " + journey.legs.joinToString(" > ") { timetable.describe(it, runs) })
                }
                assertTrue("No way for $name", journeys.isNotEmpty())
                assertTrue("$name took $searchTime", searchTime < 5.seconds)
            }
        }
    }

    /** To compare it with the timetables by hand. The times are in minutes from the one of the search. */
    private fun PlannerTimetable.describe(leg: FoundLeg, runs: RunsInPeriod): String {
        val what = when (leg) {
            is FoundLeg.Walk -> "walk ${leg.metres} m"

            is FoundLeg.Ride -> {
                val trip = when (val source = leg.source) {
                    is RideSource.Timed -> runs.tripKey(source.run)
                    is RideSource.Untimed -> untimedTripKeys[source.line]
                }
                val line = firstText(
                    "SELECT COALESCE(shortName, longName) FROM routes WHERE `key` = " +
                        "(SELECT routeKey FROM trips WHERE `key` = $trip)",
                )
                "$line ${stopName(leg.pattern.stops[leg.board])} - ${stopName(leg.pattern.stops[leg.alight])}"
            }
        }
        return "${leg.start / 60}..${leg.end / 60} $what"
    }

    private fun PlannerTimetable.stopName(stop: Int) =
        firstText("SELECT name FROM stops WHERE `key` = ${stopKeys[stop]}")

    private fun firstText(query: String): String? = database.openHelper.readableDatabase.query(query).use {
        if (it.moveToFirst()) it.getString(0) else null
    }

    private suspend fun download() {
        val importer = FeedImporter(database, Clock.System, Dispatchers.IO)
        val directory = File(context.cacheDir, "real-journeys-test")
        val fetcher = HttpTextFetcher()
        val downloader = HttpFileDownloader()
        val updater = FeedUpdater(
            snapshots = PublishedSnapshots(
                client = SnapshotClient(fetcher, downloader, SNAPSHOTS_URL),
                importer = importer,
                feedDao = database.feedDao(),
                directory = directory,
                clock = Clock.System,
                dispatcher = Dispatchers.IO,
            ),
            downloader = downloader,
            metro = CrtmMetroClient(fetcher),
            importer = importer,
            feedDao = database.feedDao(),
            directory = directory,
            clock = Clock.System,
            dispatcher = Dispatchers.IO,
        )
        TransitFeed.entries.forEach { updater.update(it) }
    }

    /** In Java, in MB. */
    @Suppress("ExplicitGarbageCollectionCall") // The garbage would hide what is really in use.
    private fun usedMemory(): Long {
        Runtime.getRuntime().gc()
        return Runtime.getRuntime().run { totalMemory() - freeMemory() } / BYTES_PER_MEGABYTE
    }

    private companion object {
        val sol = GeoPoint(40.4168, -3.7038)
        val trips = mapOf(
            "Sol - Barajas T4" to (sol to GeoPoint(40.4919, -3.5934)),
            "Chamberí - Alcalá" to (GeoPoint(40.4344, -3.6985) to GeoPoint(40.4819, -3.3643)),
            "Atocha - El Escorial" to (GeoPoint(40.4065, -3.6895) to GeoPoint(40.5894, -4.1475)),
            "Móstoles - San Sebastián de los Reyes" to (GeoPoint(40.3223, -3.8650) to GeoPoint(40.5474, -3.6261)),
            "Villaverde - Hortaleza" to (GeoPoint(40.3455, -3.6957) to GeoPoint(40.4741, -3.6413)),
        )
    }
}
