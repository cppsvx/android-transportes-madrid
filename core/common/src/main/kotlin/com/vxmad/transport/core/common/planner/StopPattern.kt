package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo

private const val INITIAL_CAPACITY = 64

/** 120 km/h, in a straight line. No bus of Madrid and almost no train of Cercanías keeps it between two stops. */
private const val MAX_METRES_PER_SECOND = 33.3

/** Many timetables have only minutes. */
private const val ROUNDING_SECONDS = 60

/**
 * The stops of a trip, by their number in the [TransitNetwork], with the times to reach and leave each
 * one. The times are in seconds from the start of the trip, and never go back. Many trips share one.
 *
 * They are arrays and not objects because there are hundreds of thousands of them.
 */
class StopPattern(
    val stops: IntArray,
    val arrivals: IntArray,
    val departures: IntArray,
    val canBoard: BooleanArray,
    val canAlight: BooleanArray,
) {
    val size: Int get() = stops.size

    /**
     * The same trip if time went backwards, from its last stop to the first one. Looking for the way
     * to arrive before a time is looking in this world for the way to leave after it.
     */
    internal val reversed: StopPattern by lazy(LazyThreadSafetyMode.PUBLICATION) {
        StopPattern(
            stops = stops.reversedArray(),
            arrivals = departures.reversedAndNegated(),
            departures = arrivals.reversedAndNegated(),
            canBoard = canAlight.reversedArray(),
            canAlight = canBoard.reversedArray(),
        )
    }

    /**
     * If something can really go so fast between any two of its stops. The feed of the interurban buses
     * has trips that go to another town in no time, and they would win every search.
     */
    fun isPossible(places: List<GeoPoint>): Boolean {
        var previous = -1
        // How much time is missing until here, from the stop where that is the most.
        var missing = 0.0
        for (position in stops.indices) {
            val hasTimes = canBoard[position] || canAlight[position]
            if (!hasTimes) continue
            if (previous >= 0) {
                val needed = places[stops[previous]].metresTo(places[stops[position]]) / MAX_METRES_PER_SECOND
                missing = (missing + needed - (arrivals[position] - departures[previous])).coerceAtLeast(0.0)
                if (missing > ROUNDING_SECONDS) return false
            }
            previous = position
        }
        return true
    }

    private fun IntArray.reversedAndNegated() = IntArray(size) { -this[lastIndex - it] }
}

/** Creates one [StopPattern] after another. */
class StopPatternBuilder {
    private var stops = IntArray(INITIAL_CAPACITY)
    private var arrivals = IntArray(INITIAL_CAPACITY)
    private var departures = IntArray(INITIAL_CAPACITY)
    private var canBoard = BooleanArray(INITIAL_CAPACITY)
    private var canAlight = BooleanArray(INITIAL_CAPACITY)
    private var size = 0

    val isEmpty: Boolean get() = size == 0

    /**
     * Adds the next stop. Nobody can use a stop without times, or with a time before the previous one:
     * the feeds have some mistakes.
     */
    fun add(stop: Int, arrival: Int?, departure: Int?, isBoardable: Boolean) {
        if (size == stops.size) grow()
        val earliest = if (size == 0) Int.MIN_VALUE else departures[size - 1]
        val arrives = arrival ?: departure
        val isUsable = arrives != null && arrives >= earliest
        val time = if (isUsable) checkNotNull(arrives) else earliest.coerceAtLeast(0)
        stops[size] = stop
        arrivals[size] = time
        departures[size] = if (isUsable) maxOf(time, departure ?: time) else time
        canBoard[size] = isUsable && isBoardable
        canAlight[size] = isUsable && size > 0
        size++
    }

    /** Returns the pattern, and starts another one. */
    fun build(): StopPattern {
        val pattern = StopPattern(
            stops = stops.copyOf(size),
            arrivals = arrivals.copyOf(size),
            departures = departures.copyOf(size),
            canBoard = canBoard.copyOf(size),
            canAlight = canAlight.copyOf(size),
        )
        size = 0
        return pattern
    }

    private fun grow() {
        val capacity = size * 2
        stops = stops.copyOf(capacity)
        arrivals = arrivals.copyOf(capacity)
        departures = departures.copyOf(capacity)
        canBoard = canBoard.copyOf(capacity)
        canAlight = canAlight.copyOf(capacity)
    }
}
