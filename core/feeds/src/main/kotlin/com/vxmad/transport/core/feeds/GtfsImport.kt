package com.vxmad.transport.core.feeds

import com.vxmad.transport.core.network.gtfs.GtfsFiles
import com.vxmad.transport.core.network.gtfs.GtfsReader
import kotlinx.datetime.LocalDate
import java.io.IOException

private const val MAX_REJECTED_PERCENT = 1
private const val PERCENT = 100

/** The feed was read, but it is not good enough to replace the data that the app has. */
class UnusableFeedException(message: String) : IOException(message)

/** The first and last days of a timetable. */
data class TimetableDays(val first: LocalDate, val last: LocalDate) {
    /** Throws an [UnusableFeedException] if [today] is not one of them. */
    fun requireToday(today: LocalDate) {
        if (today !in first..last) throw UnusableFeedException("It covers from $first to $last, without $today")
    }
}

/**
 * Writes [files], which are those of [feed], as the snapshot [snapshotId].
 *
 * Throws an [IOException] if the feed cannot be used (docs/DECISIONS.md, D12). Some rows can be
 * already written then.
 */
fun writeSnapshot(
    feed: TransitFeed,
    files: GtfsFiles,
    snapshotId: Long,
    rows: SnapshotRows,
    today: LocalDate,
): TimetableDays {
    val writer = SnapshotWriter(SnapshotKeys(snapshotId), rows, feed.expandsFrequencies)
    var rejectedCount = 0
    GtfsReader(files, feed.keepRoute) { rejectedCount++ }.read(writer)
    writer.finish()

    findProblem(writer, rejectedCount)?.let { throw UnusableFeedException(it) }
    return checkNotNull(writer.days).also { it.requireToday(today) }
}

private fun findProblem(writer: SnapshotWriter, rejectedCount: Int): String? {
    val totalCount = writer.rowCount.toLong() + rejectedCount
    return when {
        rejectedCount.toLong() * PERCENT > totalCount * MAX_REJECTED_PERCENT ->
            "$rejectedCount malformed rows of $totalCount"

        !writer.hasTrips -> "No trips"

        writer.days == null -> "No days of service"

        else -> null
    }
}
