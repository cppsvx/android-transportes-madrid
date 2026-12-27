package com.vxmad.transport.transit.kit.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.ModeAlerts
import com.vxmad.transport.core.data.AlertRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.downloads
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** [modes] are those whose operator publishes alerts, and [downloads] is the state of those of the timetables. */
internal data class AlertsUiState(
    val modes: List<ModeAlerts>,
    val isRefreshing: Boolean = false,
    val downloads: Map<TransportMode, RefreshState> = emptyMap(),
)

class AlertsViewModel(private val alerts: AlertRepository, private val refresher: FeedRefresher) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)

    /** Null while they are read. */
    internal val state: StateFlow<AlertsUiState?> =
        combine(alerts.alerts, isRefreshing, refresher.downloads(), ::AlertsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun refresh() {
        // A second request would only wait for the first one.
        if (!isRefreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                alerts.refresh()
            } finally {
                isRefreshing.value = false
            }
        }
    }

    /** The alerts need the timetable. The user asks for it, so it does not wait for Wi-Fi. */
    fun downloadTimetable(mode: TransportMode) = refresher.refreshNow(mode)
}
