package com.vxmad.transport.transit.kit.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.lines.LineBranch
import com.vxmad.transport.core.data.Line
import com.vxmad.transport.core.data.LineRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.route.destinationOf
import com.vxmad.transport.transit.kit.route.originsOf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface LineMapUiState {
    data object Loading : LineMapUiState

    /** No timetable was downloaded yet. */
    data class NoTimetable(val download: RefreshState) : LineMapUiState

    /** The line is not in the timetable: a new one can remove it. */
    data object NotFound : LineMapUiState

    /** There is at least one direction. */
    data class Found(val route: Route, val directions: List<DirectionOnMap>) : LineMapUiState
}

/** All the branches of a line in one direction. */
data class DirectionOnMap(
    val id: Int,
    /** Where most of the trips go. */
    val destination: String,
    /** Those of the main branch go first, in order. */
    val stops: List<Stop>,
    /** One for each branch, except those without a published path. */
    val paths: List<List<GeoPoint>>,
    /** Whether every branch has its path. */
    val isComplete: Boolean,
    /** Where it starts, only if another direction has the same [destination]. */
    val origin: String? = null,
)

class LineMapViewModel(private val ref: RouteRef, lines: LineRepository, private val refresher: FeedRefresher) :
    ViewModel() {
    val state: StateFlow<LineMapUiState> =
        combine(lines.line(ref) { it.onMap(lines::path) }, refresher.state(ref.mode), ::lineMapState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LineMapUiState.Loading)

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun downloadTimetable() = refresher.refreshNow(ref.mode)
}

internal fun lineMapState(line: Cached<LineMapUiState.Found?>, refresh: RefreshState): LineMapUiState =
    line.value ?: if (line.status.updatedAt == null) {
        LineMapUiState.NoTimetable(refresh)
    } else {
        LineMapUiState.NotFound
    }

/** Null if the line has no trips, so there is nothing to show. */
private suspend fun Line.onMap(pathOf: suspend (LineBranch) -> List<GeoPoint>?): LineMapUiState.Found? {
    val mainStops = directions.map { it.branches.first().stopIds.map(::stop) }
    val origins = originsOf(mainStops)
    val onMap = directions.mapIndexed { index, direction ->
        val branches = direction.branches
        val paths = branches.mapNotNull { pathOf(it) }
        DirectionOnMap(
            id = direction.id,
            destination = destinationOf(mainStops[index]),
            stops = branches.flatMap { it.stopIds }.distinct().map(::stop),
            paths = paths,
            isComplete = paths.size == branches.size,
            origin = origins[index],
        )
    }
    return if (onMap.isEmpty()) null else LineMapUiState.Found(route, onMap)
}
