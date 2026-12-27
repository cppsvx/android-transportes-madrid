package com.vxmad.transport.feature.city.parking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.parking.Parking
import com.vxmad.transport.core.data.ParkingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

internal data class ParkingUiState(val parking: Parking, val isRefreshing: Boolean = false)

class ParkingViewModel(private val repository: ParkingRepository) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)

    /** Null while the car parks are read. */
    internal val state: StateFlow<ParkingUiState?> = combine(repository.parking, isRefreshing, ::ParkingUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** The rates of the car park [id] can be newer than those of the app. */
    fun refreshDetails(id: String) {
        viewModelScope.launch { repository.refreshDetails(id) }
    }

    fun refresh() {
        // A second request would only wait for the first one.
        if (!isRefreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                repository.refresh()
            } finally {
                isRefreshing.value = false
            }
        }
    }
}
