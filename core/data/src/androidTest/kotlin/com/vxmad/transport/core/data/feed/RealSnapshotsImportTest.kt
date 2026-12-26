package com.vxmad.transport.core.data.feed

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
import com.vxmad.transport.core.data.RouteRepository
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
import org.junit.Assert.assertEquals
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

    /** The feed has the whole country: only Madrid is saved, and nothing of it is missing. */
    @Test
    fun cercaniasHasTheStationsOfMadrid() = runBlocking {
        snapshots.update(TransitFeed.CERCANIAS)
        val feeds = FeedStatusRepository(database.feedDao(), Clock.System)
        val stops = StopRepository(database.timetableDao(), feeds).stops(TransportMode.CERCANIAS).first().value
        val routes = RouteRepository(database.timetableDao(), feeds)
        val departures = DepartureRepository(database.timetableDao(), feeds)
        val stations = mapOf(
            "17000" to "Madrid-Chamartín-Clara Campoamor",
            "18000" to "Madrid-Atocha Cercanías",
            "60200" to "Aranjuez",
            "12006" to "Cercedilla",
            "70200" to "Guadalajara",
        )

        assertEquals(stations, stops.filter { it.id in stations }.associate { it.id to it.name })
        stations.forEach { (id, name) ->
            val leaving = departures.departures(TransportMode.CERCANIAS, id, Clock.System.now(), 24.hours).first().value
            assertTrue("Nothing leaves from $name", leaving.isNotEmpty())
        }
        val names = routes.routes(TransportMode.CERCANIAS).first().value.associate { it.id to it.shortName }
        val lines = names.values.filterNotNull().toSet()
        Log.i(TAG, "Cercanías: ${stops.size} stations, lines $lines")
        assertTrue("Lines are missing: $lines", lines.containsAll(listOf(1, 2, 3, 4, 5, 7, 9, 10).map { "C$it" }))
        val linesOfAtocha = routes.stopsOfRoutes(TransportMode.CERCANIAS).first()
            .filterValues { "18000" in it }.keys.map { names[it] }.toSet()
        assertEquals(setOf("C1", "C2", "C3", "C4", "C4a", "C4b", "C5", "C7", "C10"), linesOfAtocha)
        val far = stops.filterNot { it.latitude in 39.9..41.0 && it.longitude in -4.5..-3.0 }
        assertEquals("Stations of other cities", emptyList<String>(), far.map { it.name })
    }

    /** Without the proxy of its real time, a stop of EMT has the departures of the timetable, and says so. */
    @Test
    fun emtHasTheTimetableOfItsStops() = runBlocking {
        snapshots.update(TransitFeed.EMT_BUS)
        val feeds = FeedStatusRepository(database.feedDao(), Clock.System)
        val stops = StopRepository(database.timetableDao(), feeds).stops(TransportMode.EMT_BUS).first().value
        val lines = RouteRepository(database.timetableDao(), feeds).routes(TransportMode.EMT_BUS).first().value
        Log.i(TAG, "EMT: ${stops.size} stops, ${lines.size} lines")
        assertTrue("${stops.size} stops", stops.size > 4_000)
        assertTrue("${lines.size} lines", lines.size > 200)

        val timetable = DepartureRepository(database.timetableDao(), feeds)
        val cibeles = LiveDepartureRepository(timetable, sources = emptyList(), Clock.System)
            .departures(TransportMode.EMT_BUS, "72", 24.hours).first().value
        assertEquals(RealTimeState.UNSUPPORTED, cibeles.realTime)
        assertTrue("Nothing leaves from Cibeles", cibeles.departures.isNotEmpty())
        assertTrue("Something is predicted", cibeles.departures.all { it.predicted == null })
        // If frequencies.txt were expanded, the same trip would leave many times.
        val repeated = cibeles.departures.groupBy { it.tripId to it.scheduled }.filterValues { it.size > 1 }
        assertEquals("Repeated trips", emptySet<Any>(), repeated.keys)
        val busesPerTrip = cibeles.departures.groupBy { it.tripId }.maxOf { it.value.size }
        // The same trip can leave today and tomorrow.
        assertTrue("A trip leaves $busesPerTrip times", busesPerTrip <= 2)
    }

    /** Lines in every direction from Madrid, each with its first stop there and one in the town where it goes. */
    @Test
    fun interurbanBusesJoinMadridWithItsTowns() = runBlocking {
        snapshots.update(TransitFeed.INTERURBAN_BUS)
        val feeds = FeedStatusRepository(database.feedDao(), Clock.System)
        val stops = StopRepository(database.timetableDao(), feeds).stops(TransportMode.INTERURBAN_BUS).first().value
        val routes = RouteRepository(database.timetableDao(), feeds)
        val lines = routes.routes(TransportMode.INTERURBAN_BUS).first().value
        val stopsOfRoutes = routes.stopsOfRoutes(TransportMode.INTERURBAN_BUS).first()
        val withoutTrips = lines.filter { it.id !in stopsOfRoutes }.map { it.shortName }
        Log.i(TAG, "Interurban: ${stops.size} stops, ${lines.size} lines, without trips $withoutTrips")
        assertTrue("${stops.size} stops", stops.size > 6_000)
        assertTrue("${lines.size} lines", lines.size > 300)
        assertTrue("Lines without trips: $withoutTrips", withoutTrips.size < 30)

        val timetable = DepartureRepository(database.timetableDao(), feeds)
        val ends = mapOf(
            "191" to listOf("par_8_17470", "par_8_12545"), // Plaza de Castilla, Buitrago
            "423" to listOf("par_8_06165", "par_8_10999"), // Estación Sur, Aranjuez
            "551" to listOf("par_8_50069", "par_8_18912"), // Cuatro Vientos, Cebreros
            "664" to listOf("par_8_06002", "par_8_10185"), // Moncloa, San Lorenzo de El Escorial
            "824" to listOf("par_8_3542", "par_8_12243"), // Airport, Alcalá de Henares
        )
        ends.forEach { (name, stopIds) ->
            val line = lines.single { it.shortName == name }
            assertTrue("$name does not join $stopIds", stopsOfRoutes.getValue(line.id).containsAll(stopIds))
            val leaving = timetable
                .departures(TransportMode.INTERURBAN_BUS, stopIds.first(), Clock.System.now(), 24.hours)
                .first().value.filter { it.route.id == line.id }
            assertTrue("$name does not leave from Madrid", leaving.isNotEmpty())
        }
    }

    private companion object {
        val copyingDownloader = FileDownloader { url, target, _, _ ->
            File(url).copyTo(target, overwrite = true)
            FileVersion(null, null)
        }
    }
}
