package com.vxmad.transport.core.data.feed

import android.database.sqlite.SQLiteException
import com.vxmad.transport.core.data.cache.FeedDao
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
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

/** Brings the saved data of a feed up to date. */
class FeedUpdater internal constructor(
    private val downloader: FileDownloader,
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
            downloadAndImport(feed)
        } catch (e: IOException) {
            feedDao.markFailed(feed.mode)
            throw e
        } catch (e: SQLiteException) {
            // For example, because the storage is full.
            feedDao.markFailed(feed.mode)
            throw IOException("Cannot save the feed", e)
        }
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
        val known = feedDao.find(feed.mode)
            ?.takeIf { it.snapshotId != 0L }
            ?.let { FileVersion(it.etag, it.lastModified) }
        return withContext(dispatcher) {
            directory.mkdirs()
            downloader.download(feed.url, target, known) { ensureActive() }
        }
    }
}
