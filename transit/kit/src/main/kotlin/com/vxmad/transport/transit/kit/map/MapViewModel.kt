package com.vxmad.transport.transit.kit.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface MapUiState {
    /** The stops are being read. */
    data object Loading : MapUiState

    /** The operator publishes no stops. */
    data class Unavailable(val mode: TransportMode) : MapUiState

    /** No timetable was downloaded yet. */
    data class NoStops(val isDownloading: Boolean) : MapUiState

    /** [modes] are those of the stops, whose operators have to be credited. */
    data class Found(val stops: List<Stop>, val modes: List<TransportMode>) : MapUiState
}

class MapViewModel(stops: StopRepository, private val refresher: FeedRefresher) : ViewModel() {
    private val modes = MutableStateFlow<List<TransportMode>>(emptyList())

    /** The stops of the modes that were given to [show]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<MapUiState> =
        modes.filter { it.isNotEmpty() }
            .flatMapLatest { chosen ->
                combine(chosen.map { combine(stops.stops(it), refresher.state(it), ::mapState) }) { states ->
                    states.toList().together()
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MapUiState.Loading)

    fun show(modes: List<TransportMode>) {
        this.modes.value = modes
    }

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun downloadStops() = modes.value.forEach(refresher::refreshNow)
}

internal fun mapState(stops: Cached<List<Stop>>, refresh: RefreshState): MapUiState = when {
    stops.value.isNotEmpty() -> MapUiState.Found(stops.value, listOf(stops.status.mode))
    refresh == RefreshState.UNAVAILABLE -> MapUiState.Unavailable(stops.status.mode)
    else -> MapUiState.NoStops(isDownloading = refresh == RefreshState.RUNNING)
}

/** The state of several modes. If some have stops, the map shows those, and says nothing about the others. */
internal fun List<MapUiState>.together(): MapUiState {
    val found = filterIsInstance<MapUiState.Found>()
    val missing = filterIsInstance<MapUiState.NoStops>()
    return when {
        size == 1 -> single()
        found.isNotEmpty() -> MapUiState.Found(found.flatMap { it.stops }, found.flatMap { it.modes })
        missing.isNotEmpty() -> MapUiState.NoStops(isDownloading = missing.any { it.isDownloading })
        else -> first()
    }
}
