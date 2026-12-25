package com.vxmad.transport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.TransportModeRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** A mode and the state of its timetables. [status] and [refresh] are null until they are read. */
data class ModeUiState(val mode: TransportMode, val status: FeedStatus? = null, val refresh: RefreshState? = null) {
    /** Not needed when the data is fine: it is updated on its own. */
    val canRefresh: Boolean
        get() = refresh == RefreshState.IDLE && status != null && (status.isStale || status.updatedAt == null)
}

/** Backs the Home tab. */
class TransportModesViewModel(
    repository: TransportModeRepository,
    statuses: FeedStatusRepository,
    private val refresher: FeedRefresher,
) : ViewModel() {
    val modes: StateFlow<List<ModeUiState>> =
        combine(
            repository.modes.map { mode ->
                combine(statuses.status(mode), refresher.state(mode)) { status, refresh ->
                    ModeUiState(mode, status, refresh)
                }
            },
        ) { it.toList() }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = repository.modes.map(::ModeUiState),
        )

    fun refresh(mode: TransportMode) = refresher.refreshNow(mode)
}
