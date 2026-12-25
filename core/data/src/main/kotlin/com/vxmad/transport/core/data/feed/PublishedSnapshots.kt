package com.vxmad.transport.core.data.feed

import com.vxmad.transport.core.data.cache.FeedDao
import com.vxmad.transport.core.feeds.SNAPSHOT_FORMAT
import com.vxmad.transport.core.feeds.TimetableDays
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.UnusableFeedException
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import com.vxmad.transport.core.network.snapshot.SnapshotManifest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.datetime.todayIn
import java.io.File
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** Where `.github/workflows/snapshots.yml` publishes the snapshots. */
internal const val SNAPSHOTS_URL =
    "https://github.com/cppsvx/android-transportes-madrid/releases/download/snapshots-v$SNAPSHOT_FORMAT"

/** They are published every day. Older ones mean that publishing does not work. */
private val MAX_AGE = 2.days

/** Brings a feed up to date with its published snapshot (docs/DECISIONS.md, D13). */
internal class PublishedSnapshots(
    private val client: SnapshotClient,
    private val importer: FeedImporter,
    private val feedDao: FeedDao,
    /** For the downloads, which are deleted after importing them. */
    private val directory: File,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) {
    /** Throws an [IOException] if there is no good snapshot. The previous data is then still there. */
    suspend fun update(feed: TransitFeed) {
        val manifest = withContext(dispatcher) { client.manifest(feed.mode) }
        checkIsCurrent(manifest)
        val known = feedDao.find(feed.mode)?.takeIf { it.snapshotId != 0L }
        if (known?.etag == manifest.sha256) {
            feedDao.markCurrent(feed.mode, manifest.publishedAt.toEpochMilliseconds())
        } else {
            downloadAndImport(feed, manifest)
        }
    }

    private fun checkIsCurrent(manifest: SnapshotManifest) {
        if (clock.now() - manifest.publishedAt > MAX_AGE) {
            throw UnusableFeedException("The snapshot was last checked at ${manifest.publishedAt}")
        }
        TimetableDays(manifest.firstDay, manifest.lastDay).requireToday(clock.todayIn(madridTimeZone))
    }

    private suspend fun downloadAndImport(feed: TransitFeed, manifest: SnapshotManifest) {
        val file = File(directory, "${feed.name}.db")
        try {
            withContext(dispatcher) {
                directory.mkdirs()
                client.download(manifest, file) { ensureActive() }
            }
            importer.importSnapshot(feed, file, manifest)
        } finally {
            file.delete()
        }
    }
}
