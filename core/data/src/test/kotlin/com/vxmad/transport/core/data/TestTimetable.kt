package com.vxmad.transport.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.feed.FeedImporter
import com.vxmad.transport.core.data.feed.PublishedSnapshots
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.crtm.CrtmMetroClient
import com.vxmad.transport.core.network.gtfs.GtfsFiles
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import kotlinx.coroutines.Dispatchers
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.time.Clock

fun inMemoryDatabase(): TransitDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TransitDatabase::class.java)
        .allowMainThreadQueries()
        .build()

/**
 * A line from Atocha to Chamartín with two stops in between. LAB runs from Monday to Friday, except
 * on Christmas Day, when FES runs instead.
 */
val testTables = mapOf(
    "routes.txt" to """
        route_id,route_short_name,route_long_name,route_type,route_color,route_text_color
        10T1,C1,Atocha - Chamartín,2,75B6E0,FFFFFF
        40T1,C1,Valencia - Gandia,2,75B6E0,FFFFFF
    """,
    "trips.txt" to """
        route_id,service_id,trip_id,trip_headsign,direction_id,shape_id
        10T1,LAB,DAY1,,0,S1
        10T1,LAB,DAY2,,0,S1
        10T1,LAB,NIGHT,Chamartín por Sol,0,S1
        10T1,FES,HOLIDAY,,0,S1
        40T1,LAB,VALENCIA,,0,
    """,
    "stop_times.txt" to """
        trip_id,arrival_time,departure_time,stop_id,stop_sequence
        DAY1,12:10:00,12:10:00,18000,1
        DAY1,12:14:00,12:15:00,18001,2
        DAY1,12:25:00,12:25:00,17000,3
        DAY2,13:10:00,13:10:00,18000,1
        DAY2,13:14:00,13:15:00,18001,2
        DAY2,13:25:00,13:25:00,17000,3
        NIGHT,23:55:00,23:55:00,18000,1
        NIGHT,24:05:00,24:06:00,18001,2
        NIGHT,24:20:00,24:20:00,17000,3
        HOLIDAY,12:40:00,12:40:00,18000,1
        HOLIDAY,12:44:00,12:45:00,18001,2
        HOLIDAY,12:55:00,12:55:00,17000,3
        VALENCIA,12:00:00,12:00:00,65000,1
    """,
    "stops.txt" to """
        stop_id,stop_name,stop_lat,stop_lon
        18000,Atocha,40.4065,-3.6909
        18001,Recoletos,40.4234,-3.6911
        17000,Chamartín,40.4721,-3.6825
        65000,Valencia Nord,39.4665,-0.3771
    """,
    "calendar.txt" to """
        service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date
        LAB,1,1,1,1,1,0,0,20261201,20270121
    """,
    "calendar_dates.txt" to """
        service_id,date,exception_type
        LAB,20261225,2
        FES,20261225,1
    """,
    "shapes.txt" to """
        shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence
        S1,40.4065,-3.6909,1
        S1,40.4721,-3.6825,2
    """,
).mapValues { (_, text) -> text.trimIndent() }

/** The table of the stops, if the operator says that only those with these [ids] are accessible in a wheelchair. */
fun accessibleStops(vararg ids: String): Pair<String, String> {
    val (header, stops) = testTables.getValue("stops.txt").lines().let { it.first() to it.drop(1) }
    val rows = stops.map { "$it,${if (it.substringBefore(',') in ids) 1 else 2}" }
    return "stops.txt" to (listOf("$header,wheelchair_boarding") + rows).joinToString("\n")
}

fun gtfsFiles(tables: Map<String, String>) = GtfsFiles { tables[it]?.byteInputStream() }

fun gtfsZip(tables: Map<String, String>): ByteArray {
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { zip ->
        tables.forEach { (name, text) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray())
        }
    }
    return bytes.toByteArray()
}

/** For the tests of the other feeds. */
val noMetro = CrtmMetroClient { throw IOException("HTTP 404") }

/** By default nothing is published, so the app uses the files of the operators. */
internal fun TransitDatabase.publishedSnapshots(
    directory: File,
    clock: Clock,
    fetcher: TextFetcher = TextFetcher { throw IOException("HTTP 404") },
    downloader: FileDownloader = FileDownloader { _, _, _, _ -> throw IOException("HTTP 404") },
) = PublishedSnapshots(
    client = SnapshotClient(fetcher, downloader, baseUrl = "https://example.org"),
    importer = FeedImporter(this, clock, Dispatchers.IO),
    feedDao = feedDao(),
    directory = directory,
    clock = clock,
    dispatcher = Dispatchers.IO,
)

internal suspend fun TransitDatabase.import(
    tables: Map<String, String> = testTables,
    feed: TransitFeed = TransitFeed.CERCANIAS,
    clock: Clock = TestClock(),
) = FeedImporter(this, clock, Dispatchers.IO).import(feed, gtfsFiles(tables), FileVersion(etag = "v1", null))
