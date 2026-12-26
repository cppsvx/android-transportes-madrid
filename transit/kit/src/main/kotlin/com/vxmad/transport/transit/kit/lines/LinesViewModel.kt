package com.vxmad.transport.transit.kit.lines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.RouteRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.eachLineOnce
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface LinesUiState {
    data object Loading : LinesUiState

    /** Nothing was downloaded yet. */
    data class NoLines(val isDownloading: Boolean) : LinesUiState

    /** [lines] are in the order of the operator, except those of Cercanías: see [eachLineOnce]. */
    data class Found(val lines: List<Route>, val status: FeedStatus, val refresh: RefreshState) : LinesUiState
}

class LinesViewModel(private val mode: TransportMode, routes: RouteRepository, private val refresher: FeedRefresher) :
    ViewModel() {
    val state: StateFlow<LinesUiState> =
        combine(routes.routes(mode), refresher.state(mode), ::linesState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LinesUiState.Loading)

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun update() = refresher.refreshNow(mode)
}

internal fun linesState(routes: Cached<List<Route>>, refresh: RefreshState): LinesUiState =
    if (routes.value.isEmpty()) {
        LinesUiState.NoLines(isDownloading = refresh == RefreshState.RUNNING)
    } else {
        LinesUiState.Found(routes.value.eachLineOnce(), routes.status, refresh)
    }
