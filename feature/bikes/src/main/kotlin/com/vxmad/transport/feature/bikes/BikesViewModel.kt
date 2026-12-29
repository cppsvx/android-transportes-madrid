package com.vxmad.transport.feature.bikes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.common.lines.lineNameOrder
import com.vxmad.transport.core.data.BikeRepository
import com.vxmad.transport.core.data.FavouriteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal const val STOP_TIMEOUT_MILLIS = 5_000L

internal data class BikesUiState(
    val systems: List<SystemBikes>,
    val isRefreshing: Boolean = false,
    val favourites: List<BikeStationRef> = emptyList(),
) {
    /** Those of all the operators. The names of BiciMAD start with a number: 2 goes before 10. */
    val stations = systems.flatMap { it.stations }.sortedWith(compareBy(lineNameOrder) { it.name })

    /** The operators that do not answer. */
    val unavailable get() = systems.filter { it.state == BikesState.UNAVAILABLE }.map { it.system }

    /** When the operator of [station] wrote its data. */
    fun updatedAt(station: GenericBikeStation) = systems.find { it.system == station.ref.system }?.updatedAt
}

class BikesViewModel(private val bikes: BikeRepository, private val favourites: FavouriteRepository) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)

    /** Null while they are read. */
    internal val state: StateFlow<BikesUiState?> =
        combine(bikes.bikes, isRefreshing, favourites.bikeStations, ::BikesUiState)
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

    fun toggleFavourite(station: BikeStationRef) {
        viewModelScope.launch { favourites.toggle(Favourite.of(station)) }
    }
}
