package com.vxmad.transport.tools.snapshots

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.UnusableFeedException
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.sql.DriverManager
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.time.Clock
import kotlin.time.Instant

private val tables = mapOf(
    "routes.txt" to "route_id,route_short_name,route_type\n10T1,C1,2\n40T1,C1,2",
    "trips.txt" to "route_id,service_id,trip_id\n10T1,LAB,MADRID\n40T1,LAB,VALENCIA",
    "stop_times.txt" to """
        trip_id,arrival_time,departure_time,stop_id,stop_sequence
        MADRID,12:10:00,12:10:00,18000,1
        MADRID,12:25:00,12:25:00,17000,2
        VALENCIA,12:00:00,12:00:00,65000,1
    """.trimIndent(),
    "stops.txt" to """
        stop_id,stop_name,stop_lat,stop_lon
        18000,Atocha,40.4065,-3.6909
        17000,Chamartín,40.4721,-3.6825
        65000,Valencia Nord,39.4665,-0.3771
    """.trimIndent(),
    "calendar.txt" to """
        service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date
        LAB,1,1,1,1,1,0,0,20261201,20270121
    """.trimIndent(),
)

class SnapshotBuilderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val now = Instant.parse("2026-12-24T11:00:00Z")
    private val clock = object : Clock {
        override fun now() = now
    }

    /** What the operators have. A feed that is not here gives a 404. */
    private val published = TransitFeed.entries.associateWith { tables }.toMutableMap()
    private val downloader = FileDownloader { url, target, _, _ ->
        val feed = published.entries.find { it.key.url == url } ?: throw IOException("HTTP 404 from $url")
        ZipOutputStream(target.outputStream()).use { zip ->
            feed.value.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
            }
        }
        FileVersion(etag = null, lastModified = "Wed, 23 Dec 2026 03:08:50 GMT")
    }
    private val builder by lazy { SnapshotBuilder(downloader, clock, folder.root) }

    @Test
    fun `the manifest says what the snapshot has and where it comes from`() {
        val built = builder.build(TransitFeed.CERCANIAS)

        val manifest = client().manifest(TransportMode.CERCANIAS)
        assertEquals(built, manifest)
        assertEquals(now, manifest.publishedAt)
        assertEquals(LocalDate(2026, 12, 1), manifest.firstDay)
        assertEquals(LocalDate(2027, 1, 21), manifest.lastDay)
        assertEquals("Origen de los datos: Renfe Operadora", manifest.source.attribution)
        assertEquals("Wed, 23 Dec 2026 03:08:50 GMT", manifest.source.lastModified)
        assertEquals(setOf("cercanias.json", manifest.file), files())
    }

    @Test
    fun `the snapshot has the trips of every city`() {
        val manifest = builder.build(TransitFeed.CERCANIAS)

        val database = File(folder.newFolder(), "snapshot.db")
        client().download(manifest, database) {}

        assertEquals(listOf("MADRID", "VALENCIA"), database.query("SELECT tripId FROM trips ORDER BY tripId"))
        assertEquals(
            listOf("Atocha", "Chamartín", "Valencia Nord"),
            database.query("SELECT name FROM stops ORDER BY name"),
        )
    }

    @Test
    fun `the same feed gives the same file, so the phones do not download it again`() {
        assertEquals(builder.build(TransitFeed.EMT_BUS), builder.build(TransitFeed.EMT_BUS))
    }

    @Test
    fun `an expired feed is not published`() {
        val expired = tables.getValue("calendar.txt").replace("20270121", "20261223")
        published[TransitFeed.CERCANIAS] = tables + ("calendar.txt" to expired)

        assertThrows(UnusableFeedException::class.java) { builder.build(TransitFeed.CERCANIAS) }

        assertEquals(emptySet<String>(), files())
    }

    @Test
    fun `a missing feed is reported, and the others are published`() {
        published -= TransitFeed.EMT_BUS

        assertEquals(listOf(TransitFeed.EMT_BUS), buildAll(builder) {})

        assertEquals(
            setOf("cercanias.json", "interurban_bus.json"),
            files().filter { it.endsWith(".json") }.toSet(),
        )
    }

    @Test
    fun `a feed that fails for a moment is tried again`() {
        published -= TransitFeed.EMT_BUS
        var pauses = 0

        val failed = buildAll(builder) {
            pauses++
            published[TransitFeed.EMT_BUS] = tables
        }

        assertEquals(emptyList<TransitFeed>(), failed)
        assertEquals(1, pauses)
    }

    @Test
    fun `an expired feed is not tried again`() {
        val expired = tables.getValue("calendar.txt").replace("20270121", "20261223")
        published[TransitFeed.CERCANIAS] = tables + ("calendar.txt" to expired)
        var pauses = 0

        assertEquals(listOf(TransitFeed.CERCANIAS), buildAll(builder) { pauses++ })

        assertEquals(0, pauses)
    }

    /** Reads the files as the app does. */
    private fun client() = SnapshotClient(
        fetcher = TextFetcher { File(it).readText() },
        downloader = { url, target, _, _ ->
            File(url).copyTo(target)
            FileVersion(null, null)
        },
        baseUrl = folder.root.path,
    )

    private fun files() = folder.root.listFiles().orEmpty().filter { it.isFile }.map { it.name }.toSet()

    private fun File.query(sql: String): List<String> =
        DriverManager.getConnection("jdbc:sqlite:$path").use { connection ->
            connection.createStatement().use { statement ->
                val rows = statement.executeQuery(sql)
                buildList { while (rows.next()) add(rows.getString(1)) }
            }
        }
}
