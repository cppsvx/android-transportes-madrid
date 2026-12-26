package com.vxmad.transport.tools.snapshots

import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.feeds.writeSnapshot
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.gtfs.gtfsFiles
import com.vxmad.transport.core.network.snapshot.SnapshotManifest
import com.vxmad.transport.core.network.snapshot.SnapshotSource
import com.vxmad.transport.core.network.snapshot.sha256
import kotlinx.datetime.todayIn
import java.io.File
import java.io.IOException
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipFile
import kotlin.time.Clock

private const val CHANGES = "Reduced to what the app needs, and converted from GTFS to SQLite"

/** Enough of the checksum to give each version another name. */
private const val VERSION_LENGTH = 16

/** Makes the files to publish, in [directory]. */
class SnapshotBuilder(private val downloader: FileDownloader, private val clock: Clock, private val directory: File) {
    /**
     * Downloads the feed and saves its snapshot and its manifest. Throws an [IOException], without
     * leaving any file, if the feed is missing, does not cover today or has too many mistakes.
     */
    fun build(feed: TransitFeed): SnapshotManifest {
        directory.mkdirs()
        val name = feed.mode.name.lowercase()
        val zip = directory.resolve("$name.zip")
        val database = directory.resolve("$name.db")
        val compressed = directory.resolve("$name.db.gz")
        try {
            database.delete()
            val version = downloader.download(feed.url, zip, known = null) {}
            val days = ZipFile(zip).use { files ->
                SqliteSnapshot(database).use { snapshot ->
                    writeSnapshot(feed, files.gtfsFiles(), 0, snapshot, clock.todayIn(madridTimeZone))
                        .also { snapshot.commit() }
                }
            }
            database.inputStream().use { input ->
                GZIPOutputStream(compressed.outputStream()).use { input.copyTo(it) }
            }
            val checksum = compressed.sha256()
            val manifest = SnapshotManifest(
                file = "$name-${checksum.take(VERSION_LENGTH)}.db.gz",
                sha256 = checksum,
                publishedAt = clock.now(),
                firstDay = days.first,
                lastDay = days.last,
                source = feed.source(version?.lastModified),
            )
            compressed.copyTo(directory.resolve(manifest.file), overwrite = true)
            directory.resolve(SnapshotManifest.nameFor(feed.mode)).writeText(manifest.encode())
            return manifest
        } finally {
            listOf(zip, database, compressed).forEach { it.delete() }
        }
    }
}

/** The conditions of each licence are in docs/DATA_SOURCES.md. */
private fun TransitFeed.source(lastModified: String?): SnapshotSource = when (this) {
    TransitFeed.METRO -> error("The app reads it from its service")

    TransitFeed.CERCANIAS -> SnapshotSource(
        url = url,
        lastModified = lastModified,
        attribution = "Origen de los datos: Renfe Operadora",
        attributionUrl = "https://data.renfe.com",
        licence = "CC BY 4.0",
        licenceUrl = "https://creativecommons.org/licenses/by/4.0/",
        changes = "$CHANGES. Only the lines of Madrid",
    )

    TransitFeed.EMT_BUS -> SnapshotSource(
        url = url,
        lastModified = lastModified,
        attribution = "Powered by EMT de Madrid",
        attributionUrl = "https://www.emtmadrid.es",
        licence = "ODC-BY 1.0",
        licenceUrl = "https://opendatacommons.org/licenses/by/1-0/",
        changes = CHANGES,
    )

    TransitFeed.INTERURBAN_BUS -> SnapshotSource(
        url = url,
        lastModified = lastModified,
        attribution = "Powered by CRTM",
        attributionUrl = "https://www.crtm.es",
        licence = "CRTM",
        licenceUrl = "https://www.crtm.es/licencia-de-uso",
        changes = CHANGES,
    )
}
