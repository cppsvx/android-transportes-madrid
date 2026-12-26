package com.vxmad.transport.transit.kit.route

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.data.Line
import com.vxmad.transport.core.data.LineRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

class RouteViewModel(private val ref: RouteRef, lines: LineRepository, private val refresher: FeedRefresher) :
    ViewModel() {
    val state: StateFlow<RouteUiState> =
        combine(lines.line(ref, Line::toUi), refresher.state(ref.mode), ::routeState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RouteUiState.Loading)

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun updateTimetable() = refresher.refreshNow(ref.mode)
}
