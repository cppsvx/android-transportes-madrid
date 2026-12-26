package com.vxmad.transport.core.data.feed

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.cache.FeedEntity
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.gtfsZip
import com.vxmad.transport.core.data.import
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.data.noMetro
import com.vxmad.transport.core.data.publishedSnapshots
import com.vxmad.transport.core.data.testTables
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.snapshot.SnapshotManifest
import com.vxmad.transport.core.network.snapshot.sha256
import com.vxmad.transport.tools.snapshots.SnapshotBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.zip.GZIPOutputStream
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

private const val RAW_VERSION = "raw"

/** The snapshots are made by :tools:snapshots, as the published ones. */
@RunWith(RobolectricTestRunner::class)
class PublishedSnapshotsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = inMemoryDatabase()
    private val clock = TestClock()

    /** The names of the files that the app downloaded. */
    private val downloads = mutableListOf<String>()
    private val operator = FileDownloader { url, target, _, _ ->
        downloads += url.substringAfterLast('/')
        target.writeBytes(gtfsZip(testTables))
        FileVersion(RAW_VERSION, null)
    }

    /** Lazy because the folders do not exist until the test starts. */
    private val server by lazy { folder.newFolder("server") }
    private val updater by lazy {
        val directory = folder.newFolder("phone")
        val snapshots = database.publishedSnapshots(
            directory = directory,
            clock = clock,
            fetcher = TextFetcher { serverFile(it).readText() },
            downloader = { url, target, _, _ ->
                downloads += "snapshot"
                serverFile(url).copyTo(target, overwrite = true)
                FileVersion(null, null)
            },
        )
        val importer = FeedImporter(database, clock, Dispatchers.IO)
        FeedUpdater(snapshots, operator, noMetro, importer, database.feedDao(), directory, clock, Dispatchers.IO)
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `a snapshot gives the same rows as the feed of the operator`() = runBlocking {
        val manifest = publish()

        updater.update(TransitFeed.CERCANIAS)

        assertEquals(listOf("snapshot"), downloads)
        assertEquals(manifest.sha256, savedFeed().etag)
        val raw = inMemoryDatabase()
        raw.import()
        assertEquals(raw.rows(), database.rows())
        assertEquals(raw.feedDao().find(TransportMode.CERCANIAS)?.lastDay, savedFeed().lastDay)
        raw.close()
    }

    @Test
    fun `a second snapshot takes the place of the first one`() = runBlocking {
        publish()
        updater.update(TransitFeed.CERCANIAS)
        publish(testTables + ("stops.txt" to testTables.getValue("stops.txt").replace("Recoletos", "Sol")))

        updater.update(TransitFeed.CERCANIAS)

        assertEquals(listOf("snapshot", "snapshot"), downloads)
        assertEquals(listOf("Atocha", "Chamartín", "Sol"), database.column("SELECT name FROM stops ORDER BY name"))
        assertEquals(listOf("4"), database.column("SELECT COUNT(*) FROM trips"))
    }

    @Test
    fun `a snapshot that has not changed is not downloaded again`() = runBlocking {
        publish()
        updater.update(TransitFeed.CERCANIAS)
        clock.now += 1.days
        val manifest = publish()
        clock.now += 3.hours

        updater.update(TransitFeed.CERCANIAS)

        assertEquals(listOf("snapshot"), downloads)
        assertEquals(manifest.publishedAt.toEpochMilliseconds(), savedFeed().updatedAt)
    }

    @Test
    fun `a bad checksum is rejected, and the app keeps its data and asks the operator`() = runBlocking {
        database.import()
        val before = database.rows()
        val manifest = publish(testTables + ("stops.txt" to testTables.getValue("stops.txt").replace("Atocha", "?")))
        serverFile(manifest.file).appendText("damaged")

        val error = runCatching { snapshotsOnly().update(TransitFeed.CERCANIAS) }.exceptionOrNull()

        assertTrue("$error", error?.message.orEmpty().startsWith("Bad checksum"))
        assertEquals(before, database.rows())

        updater.update(TransitFeed.CERCANIAS)
        assertEquals(RAW_VERSION, savedFeed().etag)
        assertEquals(3, database.column("SELECT name FROM stops WHERE name != '?'").size)
    }

    @Test
    fun `a file that is not a snapshot is rejected, and the app asks the operator`() = runBlocking {
        val manifest = publish()
        val file = serverFile(manifest.file)
        GZIPOutputStream(file.outputStream()).use { it.write("not a database".toByteArray()) }
        serverFile(SnapshotManifest.nameFor(TransportMode.CERCANIAS))
            .writeText(manifest.copy(sha256 = file.sha256()).encode())

        updater.update(TransitFeed.CERCANIAS)

        assertEquals(RAW_VERSION, savedFeed().etag)
    }

    @Test
    fun `if publishing stops working, the app asks the operator`() = runBlocking {
        publish()
        clock.now += 2.days + 1.hours

        updater.update(TransitFeed.CERCANIAS)

        assertEquals(RAW_VERSION, savedFeed().etag)
        assertTrue("snapshot" !in downloads)
    }

    private fun publish(tables: Map<String, String> = testTables) = SnapshotBuilder(
        downloader = { _, target, _, _ ->
            target.writeBytes(gtfsZip(tables))
            FileVersion(null, null)
        },
        clock = clock,
        directory = server,
    ).build(TransitFeed.CERCANIAS)

    private fun serverFile(url: String) = File(server, url.substringAfterLast('/'))

    private fun snapshotsOnly() = database.publishedSnapshots(
        directory = folder.newFolder("other"),
        clock = clock,
        fetcher = { serverFile(it).readText() },
        downloader = { url, target, _, _ ->
            serverFile(url).copyTo(target)
            FileVersion(null, null)
        },
    )

    private suspend fun savedFeed(): FeedEntity = checkNotNull(database.feedDao().find(TransportMode.CERCANIAS))

    /** Every value of every table with data. */
    private fun TransitDatabase.rows(): Map<String, List<List<String?>>> =
        listOf("routes", "stops", "services", "service_exceptions", "pattern_stops", "trips", "shapes")
            .associateWith { table ->
                query("SELECT * FROM $table ORDER BY 1, 2", null).use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) add(List(cursor.columnCount) { cursor.getString(it) })
                    }
                }
            }

    private fun TransitDatabase.column(sql: String): List<String> = query(sql, null).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }
}
