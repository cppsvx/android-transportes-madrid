package com.vxmad.transport.core.data.feed

import android.database.sqlite.SQLiteException
import android.util.Log
import com.vxmad.transport.core.data.cache.FeedDao
import com.vxmad.transport.core.feeds.LIGHT_METRO_URL
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.crtm.CrtmMetroClient
import com.vxmad.transport.core.network.gtfs.gtfsFiles
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import kotlin.time.Clock

private const val TAG = "FeedUpdater"

/**
 * Brings the saved data of a feed up to date: with its published snapshot, or with the files of the
 * operator if there is no good one (docs/DECISIONS.md, D13). Metro is small and has no snapshot, so it
 * comes always from its service.
 */
class FeedUpdater internal constructor(
    private val snapshots: PublishedSnapshots,
    private val downloader: FileDownloader,
    private val metro: CrtmMetroClient,
    private val importer: FeedImporter,
    private val feedDao: FeedDao,
    /** For the downloads, which are deleted after importing them. */
    private val directory: File,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) {
    /** One feed at a time: an import needs much memory, and the user can ask for one during another. */
    private val mutex = Mutex()

    /**
     * Downloads and imports the feed, if there is a new version. Throws an [IOException] if it
     * cannot; the previous data is still there, marked as stale.
     */
    suspend fun update(feed: TransitFeed) = mutex.withLock {
        try {
            if (!feed.hasTimetable) {
                updateNetwork(feed)
            } else if (!updateFromSnapshot(feed)) {
                downloadAndImport(feed)
            }
        } catch (e: IOException) {
            feedDao.markFailed(feed.mode)
            throw e
        } catch (e: SQLiteException) {
            // For example, because the storage is full.
            feedDao.markFailed(feed.mode)
            throw IOException("Cannot save the feed", e)
        }
    }

    /** Deletes the data of every feed. It waits for the update that is running, if there is one. */
    suspend fun clear() = mutex.withLock {
        withContext(dispatcher) {
            importer.deleteAll()
            directory.deleteRecursively()
        }
    }

    private suspend fun updateNetwork(feed: TransitFeed) {
        val network = withContext(dispatcher) { metro.network(feed.url, LIGHT_METRO_URL) }
        if (knownVersion(feed)?.etag == network.version) {
            feedDao.markCurrent(feed.mode, clock.now().toEpochMilliseconds())
        } else {
            importer.importNetwork(feed, network)
        }
    }

    /** Returns false if there is no good snapshot. */
    private suspend fun updateFromSnapshot(feed: TransitFeed): Boolean =
        try {
            snapshots.update(feed)
            true
        } catch (e: IOException) {
            Log.w(TAG, "No snapshot of $feed, trying its operator", e)
            false
        } catch (e: SQLiteException) {
            Log.w(TAG, "Cannot read the snapshot of $feed, trying its operator", e)
            false
        }

    private suspend fun downloadAndImport(feed: TransitFeed) {
        val file = File(directory, "${feed.name}.zip")
        try {
            val version = download(feed, file)
            if (version == null) {
                feedDao.markCurrent(feed.mode, clock.now().toEpochMilliseconds())
            } else {
                withContext(dispatcher) { ZipFile(file) }.use { importer.import(feed, it.gtfsFiles(), version) }
            }
        } finally {
            file.delete()
        }
    }

    private suspend fun download(feed: TransitFeed, target: File): FileVersion? {
        val known = knownVersion(feed)
        return withContext(dispatcher) {
            directory.mkdirs()
            downloader.download(feed.url, target, known) { ensureActive() }
        }
    }

    /** Null if nothing was imported yet, or if the app now reads the same file in another way. */
    private suspend fun knownVersion(feed: TransitFeed): FileVersion? =
        feedDao.find(feed.mode)
            ?.takeIf { it.snapshotId != 0L && it.readerVersion == feed.readerVersion }
            ?.let { FileVersion(it.etag, it.lastModified) }
}
