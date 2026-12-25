package com.vxmad.transport.core.network.snapshot

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.TextFetcher
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.GZIPOutputStream
import kotlin.time.Instant

private const val BASE_URL = "https://example.org/snapshots-v1"

class SnapshotClientTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val content = "the database".toByteArray()
    private val compressed = ByteArrayOutputStream().also { bytes ->
        GZIPOutputStream(bytes).use { it.write(content) }
    }.toByteArray()
    private var manifestText = ""
    private val urls = mutableListOf<String>()
    private val client = SnapshotClient(
        fetcher = TextFetcher { url -> manifestText.also { urls += url } },
        downloader = FileDownloader { url, target, _, _ ->
            urls += url
            target.writeBytes(compressed)
            FileVersion(null, null)
        },
        baseUrl = BASE_URL,
    )

    @Test
    fun `reads the manifest of a mode`() {
        val manifest = manifest("abc")
        manifestText = manifest.encode()

        assertEquals(manifest, client.manifest(TransportMode.EMT_BUS))
        assertEquals(listOf("$BASE_URL/emt_bus.json"), urls)
    }

    @Test
    fun `a manifest with unexpected content is an error of the network`() {
        manifestText = """{"file":"emt_bus.db.gz"}"""

        assertThrows(IOException::class.java) { client.manifest(TransportMode.EMT_BUS) }
    }

    @Test
    fun `downloads and decompresses the snapshot`() {
        val checksum = File(folder.root, "expected").apply { writeBytes(compressed) }.sha256()
        val target = File(folder.newFolder(), "snapshot.db")

        client.download(manifest(checksum), target) {}

        assertEquals("the database", target.readText())
        assertEquals(listOf("$BASE_URL/emt_bus-1.db.gz"), urls)
        assertEquals(listOf("snapshot.db"), target.parentFile?.list()?.toList())
    }

    @Test
    fun `rejects a bad checksum and leaves no file`() {
        val target = File(folder.newFolder(), "snapshot.db")

        val error = assertThrows(IOException::class.java) { client.download(manifest("0".repeat(64)), target) {} }

        assertTrue(error.message.orEmpty(), error.message.orEmpty().startsWith("Bad checksum"))
        assertEquals(emptyList<String>(), target.parentFile?.list()?.toList())
    }

    @Test
    fun `the checksum is SHA-256`() {
        val file = File(folder.root, "abc").apply { writeText("abc") }

        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", file.sha256())
    }

    private fun manifest(sha256: String) = SnapshotManifest(
        file = "emt_bus-1.db.gz",
        sha256 = sha256,
        publishedAt = Instant.parse("2026-12-24T03:00:00Z"),
        firstDay = LocalDate(2026, 12, 24),
        lastDay = LocalDate(2027, 12, 31),
        source = SnapshotSource(
            url = "https://example.org/gtfs.zip",
            lastModified = null,
            attribution = "Powered by EMT de Madrid",
            attributionUrl = "https://www.emtmadrid.es",
            licence = "ODC-BY 1.0",
            licenceUrl = "https://opendatacommons.org/licenses/by/1-0/",
            changes = "Converted",
        ),
    )
}
