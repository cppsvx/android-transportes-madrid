package com.vxmad.transport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.TransportModeRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** A mode and the state of its timetables. [status] and [refresh] are null until they are read. */
data class ModeUiState(
    val mode: TransportMode,
    val status: FeedStatus? = null,
    val refresh: RefreshState? = null,
    /** Whether its timetables are downloaded also without Wi-Fi. */
    val usesMobileData: Boolean = false,
) {
    /** It was never downloaded, or the user deleted it. */
    val isMissing: Boolean
        get() = status != null && status.updatedAt == null

    /** Not needed when the data is fine: it is updated on its own. */
    val canRefresh: Boolean
        get() = refresh == RefreshState.IDLE && (isMissing || status?.isStale == true)
}

/** Backs the Home tab. The default mode of the user goes first. */
class TransportModesViewModel(
    repository: TransportModeRepository,
    statuses: FeedStatusRepository,
    private val refresher: FeedRefresher,
    settings: SettingsRepository,
) : ViewModel() {
    val modes: StateFlow<List<ModeUiState>> =
        combine(
            combine(
                repository.modes.map { mode ->
                    combine(statuses.status(mode), refresher.state(mode)) { status, refresh ->
                        ModeUiState(mode, status, refresh)
                    }
                },
            ) { it.toList() },
            settings.settings,
        ) { modes, current ->
            modes.sortedByDescending { it.mode == current.defaultMode }
                .map { it.copy(usesMobileData = current.usesMobileData) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = repository.modes.map(::ModeUiState),
        )

    fun refresh(mode: TransportMode) = refresher.refreshNow(mode)

    /** Downloads now, with any network, the modes that have no data. */
    fun downloadMissing() = modes.value.filter { it.isMissing && it.canRefresh }.forEach { refresh(it.mode) }
}
