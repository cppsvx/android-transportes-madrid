package com.vxmad.transport.core.common.planner

/** For packing the line, the time and the number of a run in a Long, which sorts them without objects. */
private const val RUN_BITS = 20
private const val TIME_BITS = 24
private const val TIME_OFFSET = 1 shl (TIME_BITS - 1)

/** A line as the search sees it: some stops in order, and a way to know when people can ride. */
internal sealed interface SearchLine {
    val stops: IntArray
}

/** A line without a timetable: its trains pass often, but nobody says when. */
internal class UntimedLine(
    /** Its position in [TransitNetwork.untimedPatterns]. */
    val index: Int,
    val pattern: StopPattern,
) : SearchLine {
    override val stops get() = pattern.stops
}

/**
 * Some trips with the same stops where none overtakes another one, by time. So the first trip that
 * leaves from a stop is also the first one to arrive at any other.
 */
internal class TimedLine(
    /** The number of each trip in the [TripRuns]. */
    val runs: IntArray,
    private val patterns: List<StopPattern>,
    private val starts: IntArray,
) : SearchLine {
    override val stops get() = patterns.first().stops

    /** It is the same for all the trips. */
    val canBoard get() = patterns.first().canBoard
    val canAlight get() = patterns.first().canAlight

    fun start(trip: Int) = starts[trip]

    fun pattern(trip: Int) = patterns[trip]

    fun arrival(trip: Int, position: Int) = starts[trip] + patterns[trip].arrivals[position]

    /** The first trip that leaves at [time] or later. It is the number of trips if there is none. */
    fun firstTrip(position: Int, time: Int): Int {
        var low = 0
        var high = runs.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (starts[middle] + patterns[middle].departures[position] < time) low = middle + 1 else high = middle
        }
        return low
    }
}

/** Puts the [runs] in lines. With [isReversed], time goes backwards. */
internal fun TransitNetwork.timedLines(runs: TripRuns, isReversed: Boolean): List<TimedLine> {
    require(runs.size < 1 shl RUN_BITS) { "Too many trips: ${runs.size}" }
    fun pattern(run: Int) = patterns[runs.patterns[run]].let { if (isReversed) it.reversed else it }
    fun start(run: Int) = if (isReversed) -runs.starts[run] else runs.starts[run]
    val order = LongArray(runs.size) { run ->
        val time = (start(run) + pattern(run).departures.first() + TIME_OFFSET).toLong()
        val line = lineOfPattern[runs.patterns[run]].toLong()
        (((line shl TIME_BITS) or time) shl RUN_BITS) or run.toLong()
    }
    order.sort()

    val lines = mutableListOf<TimedLine>()
    var first = 0
    while (first < order.size) {
        val line = order[first] ushr (RUN_BITS + TIME_BITS)
        var end = first
        while (end < order.size && order[end] ushr (RUN_BITS + TIME_BITS) == line) end++
        val sorted = IntArray(end - first) { (order[first + it] and ((1L shl RUN_BITS) - 1)).toInt() }
        lines += withoutOvertaking(sorted, ::pattern, ::start)
        first = end
    }
    return lines
}

/** Each trip goes to the first line whose last trip it does not overtake. Almost always there is only one. */
private fun withoutOvertaking(
    runs: IntArray,
    patternOf: (run: Int) -> StopPattern,
    startOf: (run: Int) -> Int,
): List<TimedLine> {
    val groups = mutableListOf<MutableList<Int>>()
    runs.forEach { run ->
        val group = groups.find { group ->
            val last = group.last()
            !patternOf(run).overtakes(patternOf(last), delay = startOf(run) - startOf(last))
        }
        if (group == null) groups += mutableListOf(run) else group += run
    }
    return groups.map { group ->
        TimedLine(
            runs = group.toIntArray(),
            patterns = group.map(patternOf),
            starts = IntArray(group.size) { startOf(group[it]) },
        )
    }
}

/** Whether a trip that starts [delay] seconds after one of [other] is before it at some stop. */
private fun StopPattern.overtakes(other: StopPattern, delay: Int): Boolean {
    if (this === other) return delay < 0
    return stops.indices.any {
        arrivals[it] + delay < other.arrivals[it] || departures[it] + delay < other.departures[it]
    }
}

/** Which lines stop at each stop, and where in the line. */
internal class LinesByStop(lines: List<SearchLine>, stopCount: Int) {
    private val firstCalls = IntArray(stopCount + 1)
    private val lineNumbers: IntArray
    private val positions: IntArray

    init {
        lines.forEach { line -> line.stops.forEach { firstCalls[it + 1]++ } }
        for (stop in 0 until stopCount) firstCalls[stop + 1] += firstCalls[stop]
        lineNumbers = IntArray(firstCalls[stopCount])
        positions = IntArray(firstCalls[stopCount])
        val next = firstCalls.copyOf()
        lines.forEachIndexed { number, line ->
            line.stops.forEachIndexed { position, stop ->
                val call = next[stop]++
                lineNumbers[call] = number
                positions[call] = position
            }
        }
    }

    inline fun forEachAt(stop: Int, action: (line: Int, position: Int) -> Unit) {
        for (call in firstCalls[stop] until firstCalls[stop + 1]) action(lineNumbers[call], positions[call])
    }
}
