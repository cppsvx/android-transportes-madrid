package com.vxmad.transport.transit.kit.route

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.lines.DayTimetable
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.common.lines.LineDirection
import com.vxmad.transport.core.data.Line
import com.vxmad.transport.core.data.refresh.RefreshState

sealed interface RouteUiState {
    data object Loading : RouteUiState

    /** No timetable was downloaded yet. */
    data class NoTimetable(val download: RefreshState) : RouteUiState

    /** The line is not in the timetable: a new one can remove it. */
    data object NotFound : RouteUiState

    data class Found(val line: LineUi, val timetable: FeedStatus, val timetableRefresh: RefreshState) : RouteUiState
}

/** [directions] is empty if the operator names the line, but gives none of its trips. */
data class LineUi(val route: Route, val directions: List<DirectionUi>)

data class DirectionUi(
    val id: Int,
    /** The most used one first. */
    val branches: List<BranchUi>,
    /** The stop of [hours]. */
    val mainStop: Stop,
    /** The normal timetable of [mainStop] for each type of day. */
    val hours: Map<DayType, DayTimetable>,
    /** Those with a timetable. The end of the line has none. */
    val boardableStopIds: Set<String>,
) {
    /** Where most of the trips go. The end of a branch can be in both directions, so it is not here. */
    val destination: String get() = destinationOf(branches.first().stops)
}

data class BranchUi(
    val stops: List<Stop>,
    /** Tells it apart from another branch with the same ends. */
    val via: String? = null,
    /** Does it if both have stops with the same names, such as two that leave from different bays of an interchange. */
    val stopCode: String? = null,
)

internal fun routeState(line: Cached<LineUi?>, refresh: RefreshState): RouteUiState {
    val found = line.value
    return when {
        found != null -> RouteUiState.Found(found, line.status, refresh)
        line.status.updatedAt == null -> RouteUiState.NoTimetable(refresh)
        else -> RouteUiState.NotFound
    }
}

internal fun Line.toUi() = LineUi(route, directions.map { toUi(it) })

private fun Line.toUi(direction: LineDirection) = DirectionUi(
    id = direction.id,
    branches = branchesOf(direction.branches.map { branch -> branch.stopIds.map(::stop) }),
    mainStop = stop(direction.mainStopId),
    hours = timetables(direction, direction.mainStopId),
    boardableStopIds = direction.boardableStopIds,
)

/** Both directions of a circular line end where they start, so the next stop tells them apart. */
internal fun destinationOf(stops: List<Stop>): String =
    (if (stops.first() == stops.last()) stops.getOrElse(1) { stops.last() } else stops.last()).name

/**
 * Where each direction starts, given the stops of its main branch. Null if its destination is enough to
 * tell it apart: some interurban lines, such as 154, have the same one in both directions.
 */
internal fun originsOf(directions: List<List<Stop>>): List<String?> {
    val destinations = directions.map(::destinationOf)
    return directions.mapIndexed { index, stops ->
        stops.first().name.takeIf { destinations.count { it == destinations[index] } > 1 }
    }
}

internal fun branchesOf(branches: List<List<Stop>>): List<BranchUi> {
    val named = mutableListOf<BranchUi>()
    branches.forEach { stops ->
        val similar = branches.filter { it !== stops && it.ends == stops.ends }
        val taken = named.filter { it.stops.ends == stops.ends }
        val via = findOwn(stops, similar, taken.mapNotNull { it.via }) { it.name }
        val stopCode = if (via == null) findOwn(stops, similar, taken.mapNotNull { it.stopCode }) { it.code } else null
        named += BranchUi(stops, via, stopCode)
    }
    return named
}

private val List<Stop>.ends get() = first().name to last().name

/**
 * What tells a branch apart from the [others]: the [label] of its first stop that the fewest of them have.
 * It is never one that is [taken]. Null if there are no others, or if all of them have the same labels.
 */
private fun findOwn(
    stops: List<Stop>,
    others: List<List<Stop>>,
    taken: List<String>,
    label: (Stop) -> String?,
): String? {
    val otherLabels = others.map { branch -> branch.mapNotNull(label).toSet() }
    return stops.mapNotNull(label)
        .filter { own -> own !in taken && otherLabels.any { own !in it } }
        .minByOrNull { own -> otherLabels.count { own in it } }
}
