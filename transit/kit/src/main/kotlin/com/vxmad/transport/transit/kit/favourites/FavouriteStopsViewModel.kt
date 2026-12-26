package com.vxmad.transport.transit.kit.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.StopDirections
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.transit.kit.departures.DeparturesUiState
import com.vxmad.transport.transit.kit.departures.departuresPeriod
import com.vxmad.transport.transit.kit.departures.departuresStates
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock

private const val STOP_TIMEOUT_MILLIS = 5_000L

data class FavouriteStop(
    val ref: StopRef,
    /** Its value is null if the timetable does not have the stop. */
    val stop: Cached<Stop?>,
    /** The direction that the user chose in the screen of the stop. Null for all of them. */
    val directionId: Int?,
    /** Null while the timetable is being read. */
    val departures: DeparturesUiState?,
) {
    /** For the list, which can only save simple types. */
    val key: String get() = "favourite/${ref.mode.name}/${ref.id}"
}

/** The favourite stops and what leaves from them. */
class FavouriteStopsViewModel(
    private val favourites: FavouriteRepository,
    private val stops: StopRepository,
    private val departures: LiveDepartureRepository,
    private val directions: StopDirections,
    private val clock: Clock,
) : ViewModel() {
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Null until they are read. It uses the network only while a screen collects it. */
    val state: StateFlow<List<FavouriteStop>?> =
        favouriteStops(favourites.favourites.map { all -> all.mapNotNull { it.toStopRef() } }, ::favouriteStop)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun reorder(order: List<StopRef>) {
        viewModelScope.launch { favourites.reorder(order.map { Favourite.of(it) }) }
    }

    fun toggleFavourite(stop: StopRef) {
        viewModelScope.launch { favourites.toggle(Favourite.of(stop)) }
    }

    fun refreshDepartures() {
        refreshes.tryEmit(Unit)
    }

    private fun favouriteStop(ref: StopRef): Flow<FavouriteStop> {
        val states: Flow<DeparturesUiState?> =
            departuresStates(departures.departures(ref.mode, ref.id, departuresPeriod), refreshes, clock)
        return combine(
            stops.stop(ref.mode, ref.id),
            directions.direction(ref),
            // The name does not wait for the departures.
            states.onStart { emit(null) },
        ) { stop, directionId, departures -> FavouriteStop(ref, stop, directionId, departures) }
    }
}

/** What [read] gives for each of [refs], in their order. A new order does not read them again. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun favouriteStops(
    refs: Flow<List<StopRef>>,
    read: (StopRef) -> Flow<FavouriteStop>,
): Flow<List<FavouriteStop>> {
    val stops = refs.map { it.toSet() }.distinctUntilChanged().flatMapLatest { set ->
        // Without flows, combine does not give anything.
        if (set.isEmpty()) flowOf(emptyMap()) else combine(set.map(read)) { all -> all.associateBy { it.ref } }
    }
    return combine(refs, stops) { order, byRef -> order.mapNotNull(byRef::get) }
}
