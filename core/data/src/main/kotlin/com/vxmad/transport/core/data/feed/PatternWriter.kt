package com.vxmad.transport.core.data.feed

import com.vxmad.transport.core.data.cache.KeyMap
import com.vxmad.transport.core.data.cache.PatternStopEntity
import com.vxmad.transport.core.data.cache.SnapshotDao
import com.vxmad.transport.core.data.cache.SnapshotKeys
import com.vxmad.transport.core.network.gtfs.GtfsStopTime

/** Writes each different sequence of stops and times once. */
internal class PatternWriter(keys: SnapshotKeys, private val stopKeys: KeyMap, dao: SnapshotDao) {
    private val patternKeys = keys.counter()
    private val rowKeys = keys.counter()
    private val rows = Batch(dao::insertPatternStops)
    private val patterns = HashMap<List<PatternStop>, Long>()

    /** Returns the key of the pattern of a trip that starts at [start], in seconds. */
    fun findOrAdd(stopTimes: List<GtfsStopTime>, start: Int): Long {
        val pattern = stopTimes.mapIndexed { index, stopTime ->
            PatternStop(
                stopKey = stopKeys[stopTime.stopId],
                sequence = stopTime.sequence,
                arrivalOffset = stopTime.arrival?.let { it.seconds - start },
                departureOffset = stopTime.departure?.let { it.seconds - start },
                isBoardable = stopTime.isPickupAllowed && index < stopTimes.lastIndex,
            )
        }
        return patterns.getOrPut(pattern) { patternKeys.next().also { add(it, pattern) } }
    }

    private fun add(patternKey: Long, pattern: List<PatternStop>) = pattern.forEach {
        rows.add(
            PatternStopEntity(
                key = rowKeys.next(),
                patternKey = patternKey,
                sequence = it.sequence,
                stopKey = it.stopKey,
                arrivalOffset = it.arrivalOffset,
                departureOffset = it.departureOffset,
                isBoardable = it.isBoardable,
            ),
        )
    }

    fun finish() = rows.flush()

    private data class PatternStop(
        val stopKey: Long,
        val sequence: Int,
        val arrivalOffset: Int?,
        val departureOffset: Int?,
        val isBoardable: Boolean,
    )
}
