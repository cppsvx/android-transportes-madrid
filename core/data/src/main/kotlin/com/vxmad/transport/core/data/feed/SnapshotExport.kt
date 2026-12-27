package com.vxmad.transport.core.data.feed

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.core.database.sqlite.transaction
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.feeds.KEYS_PER_SNAPSHOT
import com.vxmad.transport.core.feeds.SNAPSHOT_FORMAT
import com.vxmad.transport.core.feeds.SnapshotKeys
import com.vxmad.transport.core.feeds.SnapshotTable
import com.vxmad.transport.core.feeds.snapshotTables
import java.io.File

private const val PAGE_SIZE = 1_000

/**
 * Copies the snapshot [snapshotId] of the [cache] to a new [file], as those that :tools:snapshots makes: with the
 * keys from 0 and the number of the format. If it fails there is no file. [checkActive] is called often, and can
 * throw to cancel it.
 */
internal fun writeSnapshotFile(cache: TransitDatabase, snapshotId: Long, file: File, checkActive: () -> Unit) {
    SQLiteDatabase.deleteDatabase(file)
    var isComplete = false
    try {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { target ->
            target.transaction {
                snapshotTables.forEach { table ->
                    execSQL(table.createStatement)
                    TableExport(cache, table, snapshotId, checkActive).copyTo(this)
                }
                version = SNAPSHOT_FORMAT
            }
        }
        isComplete = true
    } finally {
        if (!isComplete) SQLiteDatabase.deleteDatabase(file)
    }
}

private class TableExport(
    private val cache: TransitDatabase,
    private val table: SnapshotTable,
    snapshotId: Long,
    private val checkActive: () -> Unit,
) {
    private val keys = SnapshotKeys(snapshotId).all
    private val query = "SELECT rowid, ${table.columns.joinToString()} FROM ${table.name} " +
        "WHERE rowid > ? AND ${table.columns.first()} BETWEEN ? AND ? ORDER BY rowid LIMIT $PAGE_SIZE"
    private val insert = "INSERT INTO ${table.name} VALUES (${table.columns.joinToString { "?" }})"

    /** In pages, as the import. */
    fun copyTo(target: SQLiteDatabase) {
        var position = -1L
        do {
            checkActive()
            var rows = 0
            cache.query(query, arrayOf(position, keys.first, keys.last)).use { cursor ->
                while (cursor.moveToNext()) {
                    position = cursor.getLong(0)
                    target.execSQL(insert, Array(table.columns.size) { valueOf(cursor, it) })
                    rows++
                }
            }
        } while (rows == PAGE_SIZE)
    }

    /** The column [index] of the table is the next one in the query. */
    private fun valueOf(cursor: Cursor, index: Int): Any? {
        val column = index + 1
        return when (cursor.getType(column)) {
            Cursor.FIELD_TYPE_NULL -> null
            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(column)
            Cursor.FIELD_TYPE_STRING -> cursor.getString(column)
            else -> if (table.hasKeys(table.columns[index])) fileKey(cursor.getLong(column)) else cursor.getLong(column)
        }
    }

    private fun fileKey(cacheKey: Long): Long = cacheKey % KEYS_PER_SNAPSHOT
}
