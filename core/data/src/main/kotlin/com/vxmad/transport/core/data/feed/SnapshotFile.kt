package com.vxmad.transport.core.data.feed

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.core.database.getIntOrNull
import androidx.core.database.getLongOrNull
import androidx.core.database.getStringOrNull
import androidx.core.database.sqlite.transaction
import com.vxmad.transport.core.feeds.KEYS_PER_SNAPSHOT
import com.vxmad.transport.core.feeds.PatternStopEntity
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.ServiceEntity
import com.vxmad.transport.core.feeds.ServiceExceptionEntity
import com.vxmad.transport.core.feeds.ShapeEntity
import com.vxmad.transport.core.feeds.SnapshotFormat
import com.vxmad.transport.core.feeds.SnapshotRows
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.TripEntity
import java.io.File
import java.io.IOException

private const val PAGE_SIZE = 1_000

/**
 * Copies a snapshot file, whose keys start at 0, as the snapshot [snapshotId]. If the file has an older format, it
 * is first changed to the current one. [checkActive] is called often, and can throw to cancel it.
 */
internal fun copySnapshot(file: File, snapshotId: Long, rows: SnapshotRows, checkActive: () -> Unit) {
    migrateSnapshot(file)
    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
        SnapshotCopy(database, snapshotId * KEYS_PER_SNAPSHOT, checkActive).copyTo(rows)
    }
}

/** Changes the tables of the [file] to those of the [format]. Throws an [IOException] if it does not know how. */
internal fun migrateSnapshot(file: File, format: SnapshotFormat = SnapshotFormat.current) {
    val version = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version }
    if (version == format.version) return
    val statements = format.statementsFrom(version)
    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
        database.transaction {
            statements.forEach(::execSQL)
            this.version = format.version
        }
    }
}

private class SnapshotCopy(
    private val database: SQLiteDatabase,
    private val firstKey: Long,
    private val checkActive: () -> Unit,
) {
    fun copyTo(rows: SnapshotRows) {
        copyNetwork(rows)
        copyCalendar(rows)
        copyTrips(rows)
    }

    private fun copyNetwork(rows: SnapshotRows) {
        copy("routes", "key, routeId, shortName, longName, colour, textColour", rows::insertRoutes) {
            RouteEntity(
                key = key(),
                routeId = text(),
                shortName = textOrNull(),
                longName = textOrNull(),
                colour = intOrNull(),
                textColour = intOrNull(),
            )
        }
        copy(
            "stops",
            "key, stopId, code, name, description, latitude, longitude, parentKey, isWheelchairAccessible",
            rows::insertStops,
        ) {
            StopEntity(
                key = key(),
                stopId = text(),
                code = textOrNull(),
                name = text(),
                description = textOrNull(),
                latitude = double(),
                longitude = double(),
                parentKey = keyOrNull(),
                isWheelchairAccessible = intOrNull()?.let { it != 0 },
            )
        }
        copy("shapes", "key, points", rows::insertShapes) { ShapeEntity(key = key(), points = text()) }
    }

    private fun copyCalendar(rows: SnapshotRows) {
        copy("services", "key, daysOfWeek, firstDay, lastDay", rows::insertServices) {
            ServiceEntity(key = key(), daysOfWeek = int(), firstDay = long(), lastDay = long())
        }
        copy("service_exceptions", "serviceKey, day, isAdded", rows::insertServiceExceptions) {
            ServiceExceptionEntity(serviceKey = key(), day = long(), isAdded = int() != 0)
        }
    }

    private fun copyTrips(rows: SnapshotRows) {
        copy(
            "pattern_stops",
            "key, patternKey, sequence, stopKey, arrivalOffset, departureOffset, isBoardable",
            rows::insertPatternStops,
        ) {
            PatternStopEntity(
                key = key(),
                patternKey = key(),
                sequence = int(),
                stopKey = key(),
                arrivalOffset = intOrNull(),
                departureOffset = intOrNull(),
                isBoardable = int() != 0,
            )
        }
        copy(
            "trips",
            "key, tripId, routeKey, serviceKey, patternKey, lastStopKey, shapeKey, headsign, directionId, startTime",
            rows::insertTrips,
        ) {
            TripEntity(
                key = key(),
                tripId = text(),
                routeKey = key(),
                serviceKey = key(),
                patternKey = key(),
                lastStopKey = key(),
                shapeKey = keyOrNull(),
                headsign = textOrNull(),
                directionId = intOrNull(),
                startTime = int(),
            )
        }
    }

    /** In pages, because a cursor over a large table gets slower with each block it reads. */
    private fun <T> copy(table: String, columns: String, insert: (List<T>) -> Unit, read: Row.() -> T) {
        val query = "SELECT rowid AS position, $columns FROM $table WHERE rowid > ? ORDER BY rowid LIMIT $PAGE_SIZE"
        var position = -1L
        do {
            checkActive()
            val page = database.rawQuery(query, arrayOf(position.toString())).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        position = cursor.getLong(0)
                        add(Row(cursor, firstKey).read())
                    }
                }
            }
            if (page.isNotEmpty()) insert(page)
        } while (page.size == PAGE_SIZE)
    }
}

/** Gives the values of a row one by one, in the order of the query. The first column is the position. */
private class Row(private val cursor: Cursor, private val firstKey: Long) {
    private var column = 1

    fun text(): String = cursor.getString(column++)

    fun textOrNull(): String? = cursor.getStringOrNull(column++)

    fun int(): Int = cursor.getInt(column++)

    fun intOrNull(): Int? = cursor.getIntOrNull(column++)

    fun long(): Long = cursor.getLong(column++)

    fun double(): Double = cursor.getDouble(column++)

    fun key(): Long = toKey(long())

    fun keyOrNull(): Long? = cursor.getLongOrNull(column++)?.let(::toKey)

    /** A key out of the range of its snapshot would damage the data of another one. */
    private fun toKey(key: Long): Long {
        if (key !in 0 until KEYS_PER_SNAPSHOT) throw IOException("Key out of range: $key")
        return firstKey + key
    }
}
