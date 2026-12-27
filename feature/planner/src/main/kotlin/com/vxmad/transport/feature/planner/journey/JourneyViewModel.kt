package com.vxmad.transport.feature.planner.journey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.LiveItinerary
import com.vxmad.transport.core.common.planner.withUpdates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock
import kotlin.time.Instant

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** What the detail of a journey needs from the data of the app. */
class JourneyDetails(
    /** It uses the network while it is collected. */
    val follow: (Itinerary) -> Flow<LiveItinerary>,
    /** The way of a ride over the ground. Null if the operator does not say it. */
    val path: suspend (ItineraryLeg.Ride) -> List<GeoPoint>?,
)

data class JourneyUiState(val journey: LiveItinerary, val now: Instant)

/** A journey, with real time while its screen is visible. */
class JourneyViewModel(itinerary: Itinerary, details: JourneyDetails, clock: Clock) : ViewModel() {
    val state: StateFlow<JourneyUiState> = details.follow(itinerary)
        .map { JourneyUiState(it, clock.now()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = JourneyUiState(LiveItinerary(itinerary.withUpdates(emptyMap())), clock.now()),
        )
}

sealed interface RideMapUiState {
    data object Loading : RideMapUiState

    /** Without a [path], there are only the stops. */
    data class Found(val path: List<GeoPoint>?) : RideMapUiState
}

/** The way of a ride. */
class RideMapViewModel(ride: ItineraryLeg.Ride, details: JourneyDetails) : ViewModel() {
    val state: StateFlow<RideMapUiState> = flow { emit(RideMapUiState.Found(details.path(ride))) }
        .stateIn(viewModelScope, SharingStarted.Lazily, RideMapUiState.Loading)
}
