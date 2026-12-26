package com.vxmad.transport.core.data.realtime

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.data.feed.PublishedSnapshots
import com.vxmad.transport.core.data.feed.SNAPSHOTS_URL
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.HttpTextFetcher
import com.vxmad.transport.core.network.emt.EmtProxyClient
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

private const val TAG = "RealTimeEmt"

/** Plaza de Cibeles, which has buses all day and all night. */
private const val DEFAULT_STOP = "72"

/**
 * Reads the arrivals of a stop from :server:emt-proxy, and matches them with the real timetable.
 * It is skipped without the instrumentation argument `emtProxyUrl`. Another argument, `stop`,
 * chooses the stop.
 */
@RunWith(AndroidJUnit4::class)
class RealTimeEmtTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val arguments = InstrumentationRegistry.getArguments()
    private val database = Room.inMemoryDatabaseBuilder(context, TransitDatabase::class.java).build()
    private val clock = Clock.System

    @After
    fun closeDatabase() = database.close()

    @Test
    fun aStopHasLiveArrivals() = runBlocking {
        val url = arguments.getString("emtProxyUrl").orEmpty()
        assumeTrue("There is no address of the proxy", url.isNotEmpty())
        importTimetable()

        val timetable = DepartureRepository(database.timetableDao(), FeedStatusRepository(database.feedDao(), clock))
        val source = EmtRealTimeSource(
            EmtProxyClient(HttpTextFetcher(), url),
            database.timetableDao(),
            clock,
            Dispatchers.IO,
        )
        val result = LiveDepartureRepository(timetable, listOf(source), clock)
            .departures(TransportMode.EMT_BUS, arguments.getString("stop") ?: DEFAULT_STOP, 2.hours)
            .first { it.value.realTime != RealTimeState.LOADING }.value

        val live = result.departures.filter { it.predicted != null }
        live.forEach { Log.i(TAG, "${it.route?.shortName} to ${it.destination} at ${it.predicted}, late ${it.delay}") }
        Log.i(TAG, "${live.size} live departures of ${result.departures.size}")
        assertEquals(RealTimeState.LIVE, result.realTime)
        assertTrue("No live arrivals", live.isNotEmpty())
    }

    private suspend fun importTimetable() = PublishedSnapshots(
        client = SnapshotClient(HttpTextFetcher(), HttpFileDownloader(), SNAPSHOTS_URL),
        importer = FeedImporter(database, clock, Dispatchers.IO),
        feedDao = database.feedDao(),
        directory = File(context.cacheDir, "real-time-emt-test"),
        clock = clock,
        dispatcher = Dispatchers.IO,
    ).update(TransitFeed.EMT_BUS)
}
