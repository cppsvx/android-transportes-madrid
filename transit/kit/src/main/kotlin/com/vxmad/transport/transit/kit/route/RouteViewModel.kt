package com.vxmad.transport.transit.kit.route

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.data.RouteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface RouteUiState {
    data object Loading : RouteUiState

    /** The line is not in the timetable: a new one can remove it. */
    data object NotFound : RouteUiState

    data class Found(val route: Route) : RouteUiState
}

class RouteViewModel(ref: RouteRef, routes: RouteRepository) : ViewModel() {
    val state: StateFlow<RouteUiState> =
        routes.route(ref)
            .map { route -> route.value?.let(RouteUiState::Found) ?: RouteUiState.NotFound }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RouteUiState.Loading)
}
