package com.vxmad.transport.transit.kit.departures

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.departures.DepartureBoard
import com.vxmad.transport.core.common.departures.toBoard
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** How far ahead the panel looks. At night, some lines have nothing for hours. */
internal val departuresPeriod = 6.hours

/** The next one, and two more. */
private const val DEPARTURES_PER_LINE = 3

/** The minutes that are left go down also between two updates. */
private val tickInterval = 10.seconds

/**
 * An answer can be so fast that the indicator would not see that a refresh started, and it would
 * stay on the screen.
 */
private val minRefreshTime = 500.milliseconds

data class DeparturesUiState(
    val board: DepartureBoard,
    /** The moment that the board is for. */
    val now: Instant,
    /** When the operator made the predictions. Null without them. */
    val realTimeUpdatedAt: Instant?,
    val timetable: FeedStatus,
    /** The user asked for an update, and it has not finished. */
    val isRefreshing: Boolean,
)

/**
 * The panel of a stop, which changes with the data and with the time.
 *
 * Each value of [refreshes] asks [departures] again. Until the new real time arrives, the old one
 * stays: going back to the timetable for a moment would move the lines around.
 */
internal fun departuresStates(
    departures: Flow<Cached<LiveDepartures>>,
    refreshes: Flow<Unit>,
    clock: Clock,
): Flow<DeparturesUiState> {
    val ticks = flow {
        while (true) {
            emit(Unit)
            delay(tickInterval)
        }
    }
    return combine(latestDepartures(departures, refreshes), ticks) { latest, _ -> latest.toState(clock.now()) }
}

private class Latest(val departures: Cached<LiveDepartures>, val isRefreshing: Boolean) {
    fun toState(now: Instant) = DeparturesUiState(
        board = departures.value.toBoard(now, DEPARTURES_PER_LINE),
        now = now,
        realTimeUpdatedAt = departures.value.updatedAt,
        timetable = departures.status,
        isRefreshing = isRefreshing,
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun latestDepartures(departures: Flow<Cached<LiveDepartures>>, refreshes: Flow<Unit>): Flow<Latest> =
    refreshes.map { true }.onStart { emit(false) }
        // A null is the start of a refresh.
        .transformLatest { isRefresh ->
            if (isRefresh) {
                emit(null)
                delay(minRefreshTime)
            }
            emitAll(departures)
        }
        .scan<Cached<LiveDepartures>?, Latest?>(null) { previous, new ->
            when {
                new == null -> previous?.let { Latest(it.departures, isRefreshing = true) }
                previous?.isRefreshing == true && new.value.realTime == RealTimeState.LOADING -> previous
                else -> Latest(new, isRefreshing = false)
            }
        }
        .transform { latest -> if (latest != null) emit(latest) }
