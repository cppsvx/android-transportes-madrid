package com.vxmad.transport.core.data.feed

import androidx.room.withTransaction
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.cache.FeedEntity
import com.vxmad.transport.core.data.cache.SnapshotEntity
import com.vxmad.transport.core.data.cache.SnapshotKeys
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.gtfs.GtfsFiles
import com.vxmad.transport.core.network.gtfs.GtfsReader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.todayIn
import java.io.IOException
import kotlin.time.Clock

private const val MAX_REJECTED_PERCENT = 1
private const val PERCENT = 100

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

/** The feed was read, but it is not good enough to replace the data that the app has. */
class UnusableFeedException(message: String) : IOException(message)

/**
 * Saves a GTFS feed as a new snapshot, and makes it the current one only when it is complete
 * (docs/DECISIONS.md, D12). Until then the app keeps reading the previous one.
 */
internal class FeedImporter(
    private val database: TransitDatabase,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) {
    /** One import at a time, because of the memory they need. */
    private val mutex = Mutex()

    /** Throws an [IOException] if the feed cannot be used. The previous data is then still there. */
    suspend fun import(feed: TransitFeed, files: GtfsFiles, version: FileVersion) = mutex.withLock {
        withContext(dispatcher) {
            val previousId = database.feedDao().find(feed.mode)?.snapshotId ?: 0
            // Leftovers of an import that was interrupted.
            deleteSnapshotsExcept(feed.mode, previousId)

            val snapshotId = database.snapshotDao().create(SnapshotEntity(mode = feed.mode))
            val lastDay = try {
                write(feed, files, snapshotId)
            } catch (e: IOException) {
                deleteSnapshotsExcept(feed.mode, previousId)
                throw e
            }
            database.feedDao().save(
                FeedEntity(
                    mode = feed.mode,
                    snapshotId = snapshotId,
                    updatedAt = clock.now().toEpochMilliseconds(),
                    lastDay = lastDay,
                    etag = version.etag,
                    lastModified = version.lastModified,
                ),
            )
            deleteSnapshotsExcept(feed.mode, snapshotId)
        }
    }

    /** Returns the last day of the timetable. */
    private suspend fun write(feed: TransitFeed, files: GtfsFiles, snapshotId: Long): Long? {
        val context = currentCoroutineContext()
        val writer = SnapshotWriter(SnapshotKeys(snapshotId), database.snapshotDao(), feed.expandsFrequencies)
        var rejectedCount = 0
        val cancellableFiles = GtfsFiles { table ->
            files.open(table)?.let { CancellableInputStream(it, context::ensureActive) }
        }
        GtfsReader(cancellableFiles, feed.keepRoute) { rejectedCount++ }.read(writer)
        writer.finish()
        context.ensureActive()
        findProblem(writer, rejectedCount)?.let { throw UnusableFeedException(it) }
        return writer.lastDay?.toEpochDays()
    }

    private fun findProblem(writer: SnapshotWriter, rejectedCount: Int): String? {
        val today = clock.todayIn(madridTimeZone)
        val firstDay = writer.firstDay
        val lastDay = writer.lastDay
        val totalCount = writer.rowCount.toLong() + rejectedCount
        return when {
            rejectedCount.toLong() * PERCENT > totalCount * MAX_REJECTED_PERCENT ->
                "$rejectedCount malformed rows of $totalCount"

            !writer.hasTrips -> "No trips"

            firstDay == null || lastDay == null || today !in firstDay..lastDay ->
                "It covers from $firstDay to $lastDay, without $today"

            else -> null
        }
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
