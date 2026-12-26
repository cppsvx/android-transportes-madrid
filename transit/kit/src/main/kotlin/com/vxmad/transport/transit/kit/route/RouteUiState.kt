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
    data class NoTimetable(val isDownloading: Boolean) : RouteUiState

    /** The line is not in the timetable: a new one can remove it. */
    data object NotFound : RouteUiState

    data class Found(val line: LineUi, val timetable: FeedStatus, val timetableRefresh: RefreshState) : RouteUiState
}

/** A line has at least one direction. */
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
)

internal fun routeState(line: Cached<LineUi?>, refresh: RefreshState): RouteUiState {
    val found = line.value
    return when {
        found != null -> RouteUiState.Found(found, line.status, refresh)
        line.status.updatedAt == null -> RouteUiState.NoTimetable(isDownloading = refresh == RefreshState.RUNNING)
        else -> RouteUiState.NotFound
    }
}

/** Null if the line has no trips, so there is nothing to show. */
internal fun Line.toUi(): LineUi? =
    if (directions.isEmpty()) null else LineUi(route, directions.map { toUi(it) })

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

internal fun branchesOf(branches: List<List<Stop>>): List<BranchUi> = branches.map { stops ->
    val similar = branches.filter { it !== stops && it.ends == stops.ends }
    BranchUi(stops, via = if (similar.isEmpty()) null else findVia(stops, similar))
}

private val List<Stop>.ends get() = first().name to last().name

/** The first stop that no other branch has or, if there is none, the first that the most used one does not have. */
private fun findVia(stops: List<Stop>, others: List<List<Stop>>): String? {
    val names = stops.map { it.name }
    val otherNames = others.map { branch -> branch.map { it.name }.toSet() }
    return names.find { name -> otherNames.none { name in it } } ?: names.find { it !in otherNames.first() }
}
