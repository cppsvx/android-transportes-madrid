package com.vxmad.transport.feature.city.fares

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.fares.FareProduct
import com.vxmad.transport.core.common.fares.TripFares
import com.vxmad.transport.core.data.FareRepository
import com.vxmad.transport.core.data.FaresToday
import com.vxmad.transport.core.data.StopRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate

private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val MODE_KEY = "mode"

/** The two stations of a trip. */
enum class FareTripEnd { ORIGIN, DESTINATION }

/** What the screen of the fares opens with. [originId] is a station of Metro, or null. */
data class FaresStart(val mode: TransportMode, val originId: String? = null)

internal data class FaresUiState(
    val mode: TransportMode,
    val day: LocalDate,
    val products: List<FareProduct>,
    /** Nobody has reviewed the prices for this day. */
    val isOutOfDate: Boolean,
    /** Null if the app cannot say the ticket of a trip of the [mode]. */
    val trip: FareTripUi?,
)

/** A trip of Metro. [fares] is null until it has two different stations. */
internal data class FareTripUi(val origin: Stop?, val destination: Stop?, val fares: TripFares?)

class FaresViewModel(
    start: FaresStart,
    private val savedState: SavedStateHandle,
    repository: FareRepository,
    private val stops: StopRepository,
) : ViewModel() {
    /** Null while the fares are read. */
    internal val state: StateFlow<FaresUiState?> = combine(
        savedState.getStateFlow(MODE_KEY, start.mode.name).map(TransportMode::valueOf),
        flow { emit(repository.today()) },
        station(FareTripEnd.ORIGIN, start.originId),
        station(FareTripEnd.DESTINATION, null),
        ::faresState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun select(mode: TransportMode) {
        savedState[MODE_KEY] = mode.name
    }

    fun choose(end: FareTripEnd, stationId: String) {
        savedState[end.name] = stationId
    }

    /** Null if nobody has chosen it, or if it is not in the data of Metro. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun station(end: FareTripEnd, initialId: String?): Flow<Stop?> =
        savedState.getStateFlow(end.name, initialId).flatMapLatest { id ->
            if (id == null) flowOf(null) else stops.stop(TransportMode.METRO, id).map { it.value }
        }
}

internal fun faresState(mode: TransportMode, fares: FaresToday, origin: Stop?, destination: Stop?) = FaresUiState(
    mode = mode,
    day = fares.day,
    products = fares.book.of(mode, fares.day),
    isOutOfDate = fares.book.isOutOfDate(mode, fares.day),
    trip = if (mode == TransportMode.METRO) tripOf(fares, origin, destination) else null,
)

private fun tripOf(fares: FaresToday, origin: Stop?, destination: Stop?) = FareTripUi(
    origin = origin,
    destination = destination,
    fares = if (origin == null || destination == null) null else fares.book.metro.faresOf(origin.id, destination.id),
)
