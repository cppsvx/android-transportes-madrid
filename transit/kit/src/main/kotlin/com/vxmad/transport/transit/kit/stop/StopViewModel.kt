package com.vxmad.transport.transit.kit.stop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.data.StopRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface StopUiState {
    data object Loading : StopUiState

    /** The stop is not in the timetable: a new one can remove it. */
    data object NotFound : StopUiState

    data class Found(val stop: Stop, val isFavourite: Boolean) : StopUiState
}

class StopViewModel(ref: StopRef, stops: StopRepository, private val favourites: FavouriteRepository) : ViewModel() {
    private val favourite = Favourite.of(ref)

    val state: StateFlow<StopUiState> =
        combine(stops.stop(ref.mode, ref.id), favourites.isFavourite(favourite)) { stop, isFavourite ->
            stop.value?.let { StopUiState.Found(it, isFavourite) } ?: StopUiState.NotFound
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StopUiState.Loading)

    fun toggleFavourite() {
        viewModelScope.launch { favourites.toggle(favourite) }
    }
}
