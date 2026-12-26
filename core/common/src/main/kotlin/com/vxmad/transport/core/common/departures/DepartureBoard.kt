package com.vxmad.transport.core.common.departures

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.Route
import kotlin.time.Instant

/** What the panel of a stop shows. */
data class DepartureBoard(
    /** One for each direction that the feed gives. Only one, with a null id, if it gives none. Empty at night. */
    val directions: List<DirectionDepartures>,
    val realTime: RealTimeState,
) {
    /** The lines that leave in a direction, or in any if it is null or nothing leaves in it now. */
    fun lines(directionId: Int? = null): List<LineDepartures> {
        val chosen = directions.find { it.directionId == directionId } ?: return allLines()
        return chosen.lines
    }

    /** A line without direction is in all of them, but here only once. */
    private fun allLines() = directions.flatMap { it.lines }.distinct().sortedBy { it.departures.first().time }
}

/** The lines that leave in one direction, the first one to leave first. */
data class DirectionDepartures(
    /** 0 or 1. Its meaning depends on the line, so the destinations are what describes it. */
    val directionId: Int?,
    val lines: List<LineDepartures>,
) {
    /** Without repeating them, in the order of [lines]. */
    val destinations: List<String> get() = lines.mapNotNull { it.destination }.distinct()
}

/** The next departures of a line to one destination, in order. There is at least one. */
data class LineDepartures(
    /** Null if real time added the trip and does not say its line. */
    val route: Route?,
    val destination: String?,
    val departures: List<LiveDeparture>,
)

/** A line for the passenger. Renfe publishes some lines as several routes with the same short name. */
private data class LineKey(val line: String?, val destination: String?)

/**
 * Groups the departures from [now] by direction, line and destination.
 *
 * Each line has up to [maxPerLine] departures that run. The cancelled ones between them do not
 * count, so that a cancellation is seen together with what replaces it.
 */
fun LiveDepartures.toBoard(now: Instant, maxPerLine: Int): DepartureBoard {
    val lines = departures
        .filter { it.time >= now }
        .sortedBy { it.time }
        .groupBy { LineKey(it.route?.shortName ?: it.route?.id, it.destination) }
        .values
    val linesByDirection = lines.groupBy(::directionOf) { departures ->
        LineDepartures(
            route = departures.first().route,
            destination = departures.first().destination,
            departures = departures.takeRunning(maxPerLine),
        )
    }
    return DepartureBoard(directions(linesByDirection), realTime)
}

/** A trip that real time added can have no direction, but the others of its line do. */
private fun directionOf(departures: List<LiveDeparture>): Int? = departures.firstNotNullOfOrNull { it.directionId }

/** A line without direction, where others have one, is in all of them: it is worse to hide it. */
private fun directions(lines: Map<Int?, List<LineDepartures>>): List<DirectionDepartures> {
    val unknown = lines[null].orEmpty()
    val known = lines.keys.filterNotNull().sorted()
    if (known.isEmpty()) return if (unknown.isEmpty()) emptyList() else listOf(DirectionDepartures(null, unknown))
    return known.map { id ->
        DirectionDepartures(id, (lines.getValue(id) + unknown).sortedBy { it.departures.first().time })
    }
}

private fun List<LiveDeparture>.takeRunning(count: Int): List<LiveDeparture> {
    var running = 0
    return takeWhile { departure ->
        val hasRoom = running < count
        if (!departure.isCancelled) running++
        hasRoom
    }
}
