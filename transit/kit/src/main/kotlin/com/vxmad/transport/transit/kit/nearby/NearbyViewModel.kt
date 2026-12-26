package com.vxmad.transport.transit.kit.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.NearbyStop
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.metresTo
import com.vxmad.transport.core.common.nearestTo
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.transit.kit.downloadAll
import com.vxmad.transport.transit.kit.isDownloading
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Enough for both sides of the street, and to see the other modes without scrolling much. */
private const val STOPS_PER_MODE = 5

/** The error of the location moves the user more than this all the time, and the list must not dance. */
private const val MIN_MOVE_METRES = 20

sealed interface NearbyUiState {
    /** The place is not known yet, or the stops are being read. */
    data object Loading : NearbyUiState

    /** No timetable was downloaded yet. */
    data class NoStops(val isDownloading: Boolean) : NearbyUiState

    /** The nearest stops of each mode, from near to far. The modes without stops are not there. */
    data class Found(val stops: Map<TransportMode, List<NearbyStop>>) : NearbyUiState
}

class NearbyViewModel(stops: StopRepository, private val refresher: FeedRefresher) : ViewModel() {
    private val place = MutableStateFlow<GeoPoint?>(null)

    val state: StateFlow<NearbyUiState> = nearbyStates(
        place = place.filterNotNull(),
        stops = combine(
            TransportMode.entries.map { mode -> stops.stops(mode).map { it.value }.distinctUntilChanged() },
        ) { it.toList() },
        isDownloading = refresher.isDownloading(),
        dispatcher = Dispatchers.Default,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NearbyUiState.Loading)

    fun lookFrom(place: GeoPoint) {
        this.place.value = place
    }

    fun downloadStops() = refresher.downloadAll()
}

/** [stops] has a list for each mode. */
internal fun nearbyStates(
    place: Flow<GeoPoint>,
    stops: Flow<List<List<Stop>>>,
    isDownloading: Flow<Boolean>,
    dispatcher: CoroutineDispatcher,
): Flow<NearbyUiState> {
    val moves = place.distinctUntilChanged { old, new -> old.metresTo(new) < MIN_MOVE_METRES }
    val nearest = combine(moves, stops) { from, lists ->
        lists.filter { it.isNotEmpty() }.associate { it.first().mode to it.nearestTo(from, STOPS_PER_MODE) }
    }
    return combine(nearest.conflate(), isDownloading) { found, downloading ->
        if (found.isEmpty()) NearbyUiState.NoStops(downloading) else NearbyUiState.Found(found)
    }.distinctUntilChanged().flowOn(dispatcher)
}
