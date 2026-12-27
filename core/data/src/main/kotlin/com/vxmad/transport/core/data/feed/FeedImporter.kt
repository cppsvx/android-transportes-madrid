package com.vxmad.transport.core.data.feed

import androidx.room.withTransaction
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.cache.FeedEntity
import com.vxmad.transport.core.data.cache.SnapshotEntity
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.feeds.SnapshotKeys
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.feeds.writeMetroNetwork
import com.vxmad.transport.core.feeds.writeSnapshot
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.crtm.MetroNetwork
import com.vxmad.transport.core.network.gtfs.GtfsFiles
import com.vxmad.transport.core.network.snapshot.SnapshotManifest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.todayIn
import java.io.File
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Instant

/** The tables with rows of a snapshot, and the column with their key. */
private val snapshotTables = mapOf(
    "routes" to "key",
    "stops" to "key",
    "services" to "key",
    "service_exceptions" to "serviceKey",
    "pattern_stops" to "key",
    "trips" to "key",
    "shapes" to "key",
)

/**
 * Saves a feed as a new snapshot, and makes it the current one only when it is complete
 * (docs/DECISIONS.md, D12). Until then the app keeps reading the previous one.
 *
 * Its functions throw an [IOException] if the feed cannot be used. The previous data is then still
 * there. Two imports of the same feed cannot run at once: each one deletes the unfinished ones.
 */
internal class FeedImporter(
    private val database: TransitDatabase,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) {
    /** Imports the GTFS files of the operator. */
    suspend fun import(feed: TransitFeed, files: GtfsFiles, version: FileVersion) =
        replaceSnapshot(feed, version, updatedAt = clock.now()) { snapshotId, checkActive ->
            val cancellableFiles = GtfsFiles { table ->
                files.open(table)?.let { CancellableInputStream(it, checkActive) }
            }
            val today = clock.todayIn(madridTimeZone)
            writeSnapshot(feed, cancellableFiles, snapshotId, database.snapshotDao(), today).last
        }

    /** Imports a published snapshot, which was checked before publishing it. */
    suspend fun importSnapshot(feed: TransitFeed, file: File, manifest: SnapshotManifest) =
        replaceSnapshot(
            feed,
            FileVersion(etag = manifest.sha256, lastModified = null),
            updatedAt = manifest.publishedAt,
        ) { snapshotId, checkActive ->
            copySnapshot(file, snapshotId, database.snapshotDao(), checkActive)
            manifest.lastDay
        }

    /** Imports lines and stations, which have no timetable that can end. */
    suspend fun importNetwork(feed: TransitFeed, network: MetroNetwork) =
        replaceSnapshot(
            feed,
            FileVersion(etag = network.version, lastModified = null),
            updatedAt = clock.now(),
        ) { snapshotId, _ ->
            writeMetroNetwork(network, snapshotId, database.snapshotDao())
            null
        }

    /** The next snapshots get new numbers, so what the app keeps in memory by number is still right. */
    fun deleteAll() = database.clearAllTables()

    /**
     * [write] saves the rows of the snapshot with the number it gets, and returns the last day of the
     * timetable, if there is one.
     */
    private suspend fun replaceSnapshot(
        feed: TransitFeed,
        version: FileVersion,
        updatedAt: Instant,
        write: (snapshotId: Long, checkActive: () -> Unit) -> LocalDate?,
    ) = withContext(dispatcher) {
        val context = currentCoroutineContext()
        val previousId = database.feedDao().find(feed.mode)?.snapshotId ?: 0
        // Leftovers of an import that was interrupted.
        deleteSnapshotsExcept(feed.mode, previousId)

        val snapshotId = database.snapshotDao().create(SnapshotEntity(mode = feed.mode))
        val lastDay = try {
            write(snapshotId, context::ensureActive).also { context.ensureActive() }
        } catch (e: IOException) {
            deleteSnapshotsExcept(feed.mode, previousId)
            throw e
        }
        database.feedDao().save(
            FeedEntity(
                mode = feed.mode,
                snapshotId = snapshotId,
                updatedAt = updatedAt.toEpochMilliseconds(),
                lastDay = lastDay?.toEpochDays(),
                etag = version.etag,
                lastModified = version.lastModified,
            ),
        )
        deleteSnapshotsExcept(feed.mode, snapshotId)
    }

    private suspend fun deleteSnapshotsExcept(mode: TransportMode, currentId: Long) {
        database.snapshotDao().findOthers(mode, currentId).forEach { id ->
            val keys = SnapshotKeys(id).all
            snapshotTables.forEach { (table, key) ->
                database.withTransaction {
                    database.openHelper.writableDatabase.execSQL(
                        "DELETE FROM $table WHERE $key BETWEEN ? AND ?",
                        arrayOf(keys.first, keys.last),
                    )
                }
            }
            // At the end, so that an interrupted deletion is tried again.
            database.snapshotDao().delete(id)
        }
    }
}
