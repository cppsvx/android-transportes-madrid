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
import kotlinx.coroutines.flow.filterNotNull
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

    data class Found(val stops: List<Stop>) : MapUiState
}

class MapViewModel(stops: StopRepository, private val refresher: FeedRefresher) : ViewModel() {
    private val mode = MutableStateFlow<TransportMode?>(null)

    /** The stops of the mode that was given to [show]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<MapUiState> =
        mode.filterNotNull()
            .flatMapLatest { combine(stops.stops(it), refresher.state(it), ::mapState) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MapUiState.Loading)

    fun show(mode: TransportMode) {
        this.mode.value = mode
    }

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun downloadStops() {
        mode.value?.let(refresher::refreshNow)
    }
}

internal fun mapState(stops: Cached<List<Stop>>, refresh: RefreshState): MapUiState = when {
    stops.value.isNotEmpty() -> MapUiState.Found(stops.value)
    refresh == RefreshState.UNAVAILABLE -> MapUiState.Unavailable(stops.status.mode)
    else -> MapUiState.NoStops(isDownloading = refresh == RefreshState.RUNNING)
}
