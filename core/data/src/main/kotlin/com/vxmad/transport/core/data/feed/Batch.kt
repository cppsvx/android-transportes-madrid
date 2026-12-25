package com.vxmad.transport.core.data.feed

private const val BATCH_SIZE = 1_000

/** Rows of one table that wait to be written together, which is much faster than one by one. */
internal class Batch<T>(private val insert: (List<T>) -> Unit) {
    private var rows = ArrayList<T>(BATCH_SIZE)

    fun add(row: T) {
        rows += row
        if (rows.size == BATCH_SIZE) flush()
    }

    fun flush() {
        if (rows.isNotEmpty()) insert(rows)
        rows = ArrayList(BATCH_SIZE)
    }
}
