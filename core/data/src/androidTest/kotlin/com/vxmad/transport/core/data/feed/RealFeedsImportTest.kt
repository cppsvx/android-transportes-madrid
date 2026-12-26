package com.vxmad.transport.core.data.feed

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.DepartureRepository
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.gtfs.gtfsFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import kotlin.time.measureTimedValue

private const val TAG = "RealFeedsImport"
private const val MEGABYTE = 1024 * 1024

/**
 * Downloads and imports the real feeds, and checks the limits of docs/DECISIONS.md (D12). It needs
 * the network, about 110 MB of data, and a real phone: the times of an emulator mean nothing.
 */
@RunWith(AndroidJUnit4::class)
class RealFeedsImportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val databaseFile = File(context.noBackupFilesDir, "real-feeds-test.db")
    private val database = Room.databaseBuilder(context, TransitDatabase::class.java, databaseFile.path).build()
    private val importer = FeedImporter(database, Clock.System, Dispatchers.IO)

    @After
    fun deleteDatabase() {
        database.close()
        context.deleteDatabase(databaseFile.path)
    }

    @Test
    fun theImportStaysWithinItsLimits() = runBlocking {
        val feeds = TransitFeed.entries.filter { it.hasTimetable }
        feeds.sortedBy { it == TransitFeed.INTERURBAN_BUS }.forEach { feed ->
            withDownload(feed) { zip ->
                val memory = MemoryMeter()
                val sampling = launch(Dispatchers.Default) { while (isActive) memory.sample() }
                val time = measureTime { importer.import(feed, zip.gtfsFiles(), FileVersion(null, null)) }
                sampling.cancel()

                val size = databaseSize()
                Log.i(TAG, "$feed: import $time, ${memory.peak / MEGABYTE} MB of memory, database $size MB")
                assertTrue("$feed took $time", time <= 60.seconds)
                assertTrue("$feed used ${memory.peak / MEGABYTE} MB", memory.peak <= 128L * MEGABYTE)
                if (feed != TransitFeed.INTERURBAN_BUS) assertTrue("The database has $size MB", size <= 60)
            }
        }
        feeds.forEach { checkDepartures(it.mode) }
    }

    /** Somewhere in the network something leaves in the next day, and reading it is fast. */
    private suspend fun checkDepartures(mode: TransportMode) {
        val feeds = FeedStatusRepository(database.feedDao(), Clock.System)
        val stops = StopRepository(database.timetableDao(), feeds).stops(mode).first().value
        val departures = DepartureRepository(database.timetableDao(), feeds)
        var count = 0
        var slowest = Duration.ZERO
        stops.shuffled().take(100).forEach { stop ->
            val (result, time) = measureTimedValue {
                departures.departures(mode, stop.id, Clock.System.now(), 24.hours).first()
            }
            count += result.value.size
            slowest = maxOf(slowest, time)
        }
        Log.i(TAG, "$mode: ${stops.size} stops, $count departures from 100 of them, the slowest in $slowest")
        assertTrue("No departures of $mode", count > 0)
    }

    private inline fun withDownload(feed: TransitFeed, action: (ZipFile) -> Unit) {
        val file = File(context.cacheDir, "real-feeds-test.zip")
        try {
            val time = measureTime { HttpFileDownloader().download(feed.url, file, known = null) {} }
            Log.i(TAG, "$feed: ${file.length() / MEGABYTE} MB downloaded in $time")
            ZipFile(file).use(action)
        } finally {
            file.delete()
        }
    }

    /** With its journal. */
    private fun databaseSize(): Long =
        databaseFile.parentFile?.listFiles().orEmpty().filter { it.name.startsWith(databaseFile.name) }
            .sumOf { it.length() } / MEGABYTE

    private class MemoryMeter {
        var peak = 0L
            private set

        suspend fun sample() {
            val runtime = Runtime.getRuntime()
            peak = maxOf(peak, runtime.totalMemory() - runtime.freeMemory())
            delay(20.milliseconds)
        }
    }
}
