package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.GeoPoint

/**
 * The stops and lines of every mode, on any day. Stops and patterns are known by their position in
 * these lists. It takes a while to create, and then it is good for many searches.
 */
class TransitNetwork(
    val stops: List<GeoPoint>,
    /** Those of the trips with a timetable. */
    val patterns: List<StopPattern>,
    /** Those of the lines without one, with times that are only an estimate. See [estimatedPattern]. */
    val untimedPatterns: List<StopPattern>,
    /** The [stops] that their operator says that are accessible in a wheelchair. */
    val accessibleStops: Set<Int> = emptySet(),
) {
    internal val walks = WalkGraph(stops)

    /**
     * The trips with the same stops are one line for the search, whatever their times are. This has the
     * number of the line of each pattern.
     */
    internal val lineOfPattern: IntArray = run {
        val lines = HashMap<StopSequence, Int>()
        IntArray(patterns.size) { lines.getOrPut(StopSequence(patterns[it])) { lines.size } }
    }

    private class StopSequence(private val pattern: StopPattern) {
        private val hash = pattern.stops.contentHashCode()

        override fun hashCode() = hash

        override fun equals(other: Any?) = other is StopSequence &&
            pattern.stops.contentEquals(other.pattern.stops) &&
            pattern.canBoard.contentEquals(other.pattern.canBoard) &&
            pattern.canAlight.contentEquals(other.pattern.canAlight)
    }
}

/**
 * The trips that run around the time of a search. Each one is a pattern of the [TransitNetwork] and
 * the time when it starts, in seconds from any moment that the whole search shares.
 */
class TripRuns(val patterns: IntArray, val starts: IntArray) {
    init {
        require(patterns.size == starts.size) { "${patterns.size} patterns and ${starts.size} starts" }
    }

    val size: Int get() = patterns.size
}

/** When the lines without a timetable are open, in the seconds of the [TripRuns]. In order. */
class OpeningHours(private val periods: List<IntRange>) {
    internal val reversed: OpeningHours get() = OpeningHours(periods.map { -it.last..-it.first }.reversed())

    /** [time] or, if they are closed, when they open. Null if they do not open again. */
    internal fun firstOpenFrom(time: Int): Int? =
        periods.firstOrNull { time <= it.last }?.let { maxOf(time, it.first) }
}
