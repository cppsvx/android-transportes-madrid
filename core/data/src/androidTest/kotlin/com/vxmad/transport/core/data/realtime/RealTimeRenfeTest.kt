package com.vxmad.transport.core.data.realtime

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.HttpTextFetcher
import com.vxmad.transport.core.network.gtfs.gtfsFiles
import com.vxmad.transport.core.network.gtfsrt.GtfsRtClient
import com.vxmad.transport.core.network.gtfsrt.RenfeTripUpdates
import com.vxmad.transport.core.network.gtfsrt.TripStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.measureTimedValue

private const val TAG = "RealTimeRenfe"
private const val MADRID_PREFIX = "10"

/**
 * Asks Renfe for the real time of every station of Madrid, and matches it with the real timetable.
 * It needs the network and trains: from about 1:00 to 5:30 there are none, and it is skipped.
 */
@RunWith(AndroidJUnit4::class)
class RealTimeRenfeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, TransitDatabase::class.java).build()
    private val clock = Clock.System
    private val renfe = RenfeTripUpdates(GtfsRtClient(HttpTextFetcher()))

    @After
    fun closeDatabase() = database.close()

    @Test
    fun theLiveTrainsHavePredictions() = runBlocking {
        importTimetable()
        val expected = findTrainsWithDepartures()
        assumeTrue("There are no trains with stops left now", expected.isNotEmpty())

        val feeds = FeedStatusRepository(database.feedDao(), clock)
        val repository = LiveDepartureRepository(
            timetable = DepartureRepository(database.timetableDao(), feeds),
            sources = listOf(
                GtfsRealTimeSource(TransportMode.CERCANIAS, renfe, database.timetableDao(), clock, Dispatchers.IO),
            ),
            clock = clock,
        )
        val stops = StopRepository(database.timetableDao(), feeds).stops(TransportMode.CERCANIAS).first().value
        val found = HashSet<String>()
        stops.forEach { stop ->
            val (result, time) = measureTimedValue {
                repository.departures(TransportMode.CERCANIAS, stop.id, 2.hours)
                    .first { it.value.realTime != RealTimeState.LOADING }.value
            }
            assertTrue("${stop.name}: ${result.realTime}", result.realTime == RealTimeState.LIVE)
            found += log(stop.name, result, "$time").map(renfe::tripKey)
        }

        // Some can start the way to their last stop during the test.
        val stillExpected = expected intersect findTrainsWithDepartures()
        val missing = stillExpected - found
        Log.i(TAG, "${stillExpected.size} trains with stops left, ${missing.size} without a prediction: $missing")
        assertTrue("Without a prediction: $missing", missing.isEmpty())
    }

    /**
     * The trains of Madrid whose next stop is not the last one, by [RenfeTripUpdates.tripKey]. The
     * cancelled ones have no stops in the feed, and never a prediction.
     */
    private suspend fun findTrainsWithDepartures(): Set<String> {
        val trips = renfe.load().trips
            .filter { it.tripId.startsWith(MADRID_PREFIX) && it.status != TripStatus.CANCELLED }
        val lastStops = database.timetableDao().findTripStops(TransportMode.CERCANIAS, trips.map { it.tripId })
            .associate { it.tripId to it.stopId }
        Log.i(TAG, "${trips.size} trains, ${lastStops.size} in the timetable")
        return trips.filter { it.tripId in lastStops && it.stops.lastOrNull()?.stopId != lastStops[it.tripId] }
            .mapTo(HashSet()) { renfe.tripKey(it.tripId) }
    }

    /** Returns the trips with a prediction. */
    private fun log(stop: String, result: LiveDepartures, time: String): List<String> {
        val live = result.departures.filter { it.predicted != null }
        live.firstOrNull()?.let {
            val line = it.route?.shortName
            Log.i(TAG, "$stop: $line to ${it.destination} at ${it.predicted}, late ${it.delay} ($time)")
        }
        return live.map { it.tripId }
    }

    private suspend fun importTimetable() {
        val file = File(context.cacheDir, "real-time-test.zip")
        try {
            HttpFileDownloader().download(TransitFeed.CERCANIAS.url, file, known = null) {}
            ZipFile(file).use {
                FeedImporter(database, clock, Dispatchers.IO)
                    .import(TransitFeed.CERCANIAS, it.gtfsFiles(), FileVersion(null, null))
            }
        } finally {
            file.delete()
        }
    }
}
