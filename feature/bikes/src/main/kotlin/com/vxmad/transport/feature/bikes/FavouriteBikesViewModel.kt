package com.vxmad.transport.feature.bikes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.data.BikeRepository
import com.vxmad.transport.core.data.FavouriteRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A station that the user starred. */
internal data class FavouriteBikeStation(
    val ref: BikeStationRef,
    /** What is known of its operator. */
    val state: BikesState,
    /** Null if the operator is not [BikesState.LOADED], or has no such station any more. */
    val station: GenericBikeStation?,
)

/** The starred bike stations, in the order in which the user starred them. */
internal val FavouriteRepository.bikeStations: Flow<List<BikeStationRef>>
    get() = favourites.map { all -> all.mapNotNull { it.toBikeStationRef() } }.distinctUntilChanged()

/** Without [favourites] it does not collect [bikes], which uses the network. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun favouriteBikes(
    favourites: Flow<List<BikeStationRef>>,
    bikes: Flow<List<SystemBikes>>,
): Flow<List<FavouriteBikeStation>> = favourites.flatMapLatest { refs ->
    if (refs.isEmpty()) flowOf(emptyList()) else bikes.map { systems -> refs.mapNotNull { it.findIn(systems) } }
}

private fun BikeStationRef.findIn(systems: List<SystemBikes>): FavouriteBikeStation? =
    systems.find { it.system == system }?.let { bikes ->
        FavouriteBikeStation(this, bikes.state, bikes.stations.find { it.ref == this })
    }

class FavouriteBikesViewModel(bikes: BikeRepository, private val favourites: FavouriteRepository) : ViewModel() {
    internal val state: StateFlow<List<FavouriteBikeStation>> =
        favouriteBikes(favourites.bikeStations, bikes.bikes)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    fun toggleFavourite(station: BikeStationRef) {
        viewModelScope.launch { favourites.toggle(Favourite.of(station)) }
    }
}
