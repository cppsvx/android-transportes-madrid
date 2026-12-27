package com.vxmad.transport.feature.bikes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.common.lines.lineNameOrder
import com.vxmad.transport.core.data.BikeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The stations of each operator are in the order of their names. */
internal data class BikesUiState(val systems: List<SystemBikes>, val isRefreshing: Boolean = false)

class BikesViewModel(private val bikes: BikeRepository) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)

    /** Null while they are read. */
    internal val state: StateFlow<BikesUiState?> =
        combine(bikes.bikes.map { systems -> systems.map { it.inOrder() } }, isRefreshing, ::BikesUiState)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun refresh() {
        // A second request would only wait for the first one.
        if (!isRefreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                bikes.refresh()
            } finally {
                isRefreshing.value = false
            }
        }
    }
}

/** The names of BiciMAD start with a number: 2 goes before 10. */
internal fun SystemBikes.inOrder() = copy(stations = stations.sortedWith(compareBy(lineNameOrder) { it.name }))
