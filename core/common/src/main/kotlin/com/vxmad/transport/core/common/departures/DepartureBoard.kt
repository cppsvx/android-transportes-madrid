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
    /** Of every direction. A line that goes to the same place in both is here only once. */
    val allLines: List<LineDepartures>,
    val realTime: RealTimeState,
) {
    /** The lines that leave in a direction, or in any if it is null or nothing leaves in it now. */
    fun lines(directionId: Int? = null): List<LineDepartures> =
        directions.find { it.directionId == directionId }?.lines ?: allLines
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
    return DepartureBoard(
        directions = directions(lines, maxPerLine),
        allLines = lines.toLineDepartures(maxPerLine),
        realTime = realTime,
    )
}

private fun directions(lines: Collection<List<LiveDeparture>>, maxPerLine: Int): List<DirectionDepartures> {
    val ids = lines.flatten().map { it.directionId }.distinct()
    val known = ids.filterNotNull().sorted()
    // Without any known direction, there is only the null one, or none if nothing leaves.
    return known.ifEmpty { ids }.map { id ->
        DirectionDepartures(id, lines.map { it.inDirection(id) }.toLineDepartures(maxPerLine))
    }
}

/**
 * The departures of a line in a direction. A trip that real time added can have no direction: it goes
 * in those of its line, or in all if its line has none, because it is worse to hide it.
 */
private fun List<LiveDeparture>.inDirection(id: Int?): List<LiveDeparture> {
    val isElsewhere = none { it.directionId == id } && any { it.directionId != null }
    return if (isElsewhere) emptyList() else filter { it.directionId == id || it.directionId == null }
}

/** Each element has the departures of a line, in order. The first line to leave goes first. */
private fun Collection<List<LiveDeparture>>.toLineDepartures(maxPerLine: Int): List<LineDepartures> =
    filter { it.isNotEmpty() }
        .map { departures ->
            LineDepartures(
                route = departures.first().route,
                destination = departures.first().destination,
                departures = departures.takeRunning(maxPerLine),
            )
        }
        .sortedBy { it.departures.first().time }

private fun List<LiveDeparture>.takeRunning(count: Int): List<LiveDeparture> {
    var running = 0
    return takeWhile { departure ->
        val hasRoom = running < count
        if (!departure.isCancelled) running++
        hasRoom
    }
}
