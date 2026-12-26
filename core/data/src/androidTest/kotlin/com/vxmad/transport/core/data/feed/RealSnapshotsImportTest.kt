package com.vxmad.transport.core.data.feed

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.HttpTextFetcher
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

private const val TAG = "RealSnapshotsImport"

/**
 * Downloads and imports the published snapshots, as the app does. Before publishing them, it can
 * read those of `./gradlew :tools:snapshots:run` instead: copy them to a folder of the phone, and
 * give it in the instrumentation argument `snapshots`.
 */
@RunWith(AndroidJUnit4::class)
class RealSnapshotsImportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val localDirectory: String? = InstrumentationRegistry.getArguments().getString("snapshots")
    private val databaseFile = File(context.noBackupFilesDir, "real-snapshots-test.db")
    private val database = Room.databaseBuilder(context, TransitDatabase::class.java, databaseFile.path).build()
    private val snapshots = PublishedSnapshots(
        client = if (localDirectory == null) {
            SnapshotClient(HttpTextFetcher(), HttpFileDownloader(), SNAPSHOTS_URL)
        } else {
            SnapshotClient(TextFetcher { File(it).readText() }, copyingDownloader, localDirectory)
        },
        importer = FeedImporter(database, Clock.System, Dispatchers.IO),
        feedDao = database.feedDao(),
        directory = File(context.cacheDir, "real-snapshots-test"),
        clock = Clock.System,
        dispatcher = Dispatchers.IO,
    )

    @After
    fun deleteDatabase() {
        database.close()
        context.deleteDatabase(databaseFile.path)
    }

    @Test
    fun everySnapshotHasDepartures() = runBlocking {
        val feeds = FeedStatusRepository(database.feedDao(), Clock.System)
        val stopRepository = StopRepository(database.timetableDao(), feeds)
        val departureRepository = DepartureRepository(database.timetableDao(), feeds)
        TransitFeed.entries.filter { it.hasTimetable }.forEach { feed ->
            val time = measureTime { snapshots.update(feed) }

            val stops = stopRepository.stops(feed.mode).first().value
            val departureCount = stops.shuffled().take(100).sumOf { stop ->
                departureRepository.departures(feed.mode, stop.id, Clock.System.now(), 24.hours).first().value.size
            }
            Log.i(TAG, "$feed: updated in $time, ${stops.size} stops, $departureCount departures from 100 of them")
            assertTrue("$feed took $time", time <= 60.seconds)
            assertTrue("No departures of $feed", departureCount > 0)
        }
    }

    private companion object {
        val copyingDownloader = FileDownloader { url, target, _, _ ->
            File(url).copyTo(target, overwrite = true)
            FileVersion(null, null)
        }
    }
}
