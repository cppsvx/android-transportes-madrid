package com.vxmad.transport.transit.kit.stop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.RouteRepository
import com.vxmad.transport.core.data.StopDirections
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.departures.DeparturesUiState
import com.vxmad.transport.transit.kit.departures.departuresPeriod
import com.vxmad.transport.transit.kit.departures.departuresStates
import com.vxmad.transport.transit.kit.displayName
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock

private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface StopUiState {
    data object Loading : StopUiState

    /** No timetable was downloaded yet. */
    data class NoTimetable(val isDownloading: Boolean) : StopUiState

    /** The stop is not in the timetable: a new one can remove it. */
    data object NotFound : StopUiState

    data class Found(
        val stop: Stop,
        val isFavourite: Boolean,
        val timetableRefresh: RefreshState,
        /** The direction that the user chose here. Null for all of them. */
        val directionId: Int? = null,
        /** The lines that stop here on any day, each one once. */
        val lines: List<Route> = emptyList(),
    ) : StopUiState
}

class StopViewModel(
    private val ref: StopRef,
    stops: StopRepository,
    routes: RouteRepository,
    departureRepository: LiveDepartureRepository,
    private val favourites: FavouriteRepository,
    private val directions: StopDirections,
    private val refresher: FeedRefresher,
    clock: Clock,
) : ViewModel() {
    private val favourite = Favourite.of(ref)
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val state: StateFlow<StopUiState> =
        combine(
            stops.stop(ref.mode, ref.id),
            favourites.isFavourite(favourite),
            refresher.state(ref.mode),
            directions.direction(ref),
            routes.routesAt(ref),
            ::stopState,
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StopUiState.Loading)

    /**
     * Null while the timetable is being read. It uses the network only while a screen collects it.
     */
    val departures: StateFlow<DeparturesUiState?> =
        departuresStates(departureRepository.departures(ref.mode, ref.id, departuresPeriod), refreshes, clock)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun toggleFavourite() {
        viewModelScope.launch { favourites.toggle(favourite) }
    }

    fun selectDirection(directionId: Int?) {
        viewModelScope.launch { directions.choose(ref, directionId) }
    }

    fun refreshDepartures() {
        refreshes.tryEmit(Unit)
    }

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun updateTimetable() = refresher.refreshNow(ref.mode)
}

internal fun stopState(
    stop: Cached<Stop?>,
    isFavourite: Boolean,
    refresh: RefreshState,
    directionId: Int?,
    routes: List<Route>,
): StopUiState {
    val found = stop.value
    return when {
        found != null -> StopUiState.Found(found, isFavourite, refresh, directionId, routes.lines())
        stop.status.updatedAt == null -> StopUiState.NoTimetable(isDownloading = refresh == RefreshState.RUNNING)
        else -> StopUiState.NotFound
    }
}

/** Renfe publishes some lines as several routes with the same short name. */
private fun List<Route>.lines() = distinctBy { it.displayName }
