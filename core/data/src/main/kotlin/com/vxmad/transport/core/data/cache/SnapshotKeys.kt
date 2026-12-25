package com.vxmad.transport.core.data.cache

/** The keys of a snapshot go from `id * KEYS_PER_SNAPSHOT` to just before those of the next one. */
internal const val KEYS_PER_SNAPSHOT = 16_777_216L

/**
 * Gives the rows of a snapshot their keys. They are numbers because the identifiers of the feeds
 * are long texts (up to 60 characters), which would be repeated in every table.
 */
internal class SnapshotKeys(snapshotId: Long) {
    val all: LongRange = snapshotId * KEYS_PER_SNAPSHOT until (snapshotId + 1) * KEYS_PER_SNAPSHOT

    /** A counter for one table. */
    fun counter() = KeyCounter(all)
}

internal class KeyCounter(private val keys: LongRange) {
    private var next = keys.first

    fun next(): Long {
        check(next in keys) { "Too many rows in one table" }
        return next++
    }
}

/** The key of each identifier, created the first time it is used. */
internal class KeyMap(private val counter: KeyCounter) {
    private val keys = HashMap<String, Long>()

    operator fun get(id: String): Long = keys.getOrPut(id, counter::next)
}
