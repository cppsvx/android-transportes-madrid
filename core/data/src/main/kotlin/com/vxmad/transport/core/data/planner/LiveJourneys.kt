package com.vxmad.transport.core.data.planner

import android.util.Log
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.LiveItinerary
import com.vxmad.transport.core.common.planner.RideUpdate
import com.vxmad.transport.core.common.planner.withUpdates
import com.vxmad.transport.core.data.CallOfTrip
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.realtime.RealTimeAnswer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val TAG = "LiveJourneys"

/** The operators say nothing of the trips that are further than this. */
private val horizon = 2.hours

/** Follows a journey that was planned with the timetable, with the real time of its rides. */
class LiveJourneys(
    private val departures: LiveDepartureRepository,
    private val clock: Clock,
    private val refreshInterval: Duration = 30.seconds,
) {
    /**
     * It gives the timetable at once, and then a new value every [refreshInterval], also without real time.
     *
     * It uses the network while it is collected, so collect it only while the screen is visible.
     */
    fun follow(itinerary: Itinerary): Flow<LiveItinerary> = flow {
        if (itinerary.ridesToAsk().isNotEmpty()) {
            emit(LiveItinerary(itinerary.withUpdates(emptyMap()), RealTimeState.LOADING))
        }
        while (true) {
            emit(itinerary.withRealTime())
            delay(refreshInterval)
        }
    }

    private suspend fun Itinerary.withRealTime(): LiveItinerary {
        val updates = HashMap<Int, RideUpdate>()
        val times = ArrayList<Instant>()
        var hasFailed = false
        ridesToAsk().forEach { (index, ride) ->
            try {
                val answer = departures.trip(ride.route.mode, ride.toCalls())
                if (answer.departures.isNotEmpty()) {
                    updates[index] = ride.toUpdate(answer)
                    times += answer.updatedAt
                }
            } catch (e: IOException) {
                Log.w(TAG, "No real time of ${ride.route.mode}", e)
                hasFailed = true
            }
        }
        val state = when {
            // Part of the journey without real time could be late, and the user has to know it.
            hasFailed -> RealTimeState.UNAVAILABLE

            updates.isNotEmpty() -> RealTimeState.LIVE

            else -> RealTimeState.UNSUPPORTED
        }
        return LiveItinerary(withUpdates(updates), state, times.minOrNull().takeIf { state == RealTimeState.LIVE })
    }

    /** With their positions. */
    private fun Itinerary.ridesToAsk(): List<Pair<Int, ItineraryLeg.Ride>> {
        val now = clock.now()
        return legs.mapIndexedNotNull { index, leg ->
            val isNear = leg.start - horizon <= now && now <= leg.end + horizon
            val ride = leg as? ItineraryLeg.Ride
            if (ride?.trip != null && isNear && departures.hasRealTime(ride.route.mode)) index to ride else null
        }
    }
}

private fun ItineraryLeg.Ride.toCalls(): List<CallOfTrip> {
    val trip = checkNotNull(trip)
    return calls.map { call ->
        val departure = ScheduledDeparture(
            tripId = trip.tripId,
            serviceDay = trip.serviceDay,
            route = route,
            destination = destination,
            directionId = directionId,
            stopSequence = checkNotNull(call.sequence),
            time = call.departure,
        )
        CallOfTrip(call.stop.id, departure)
    }
}

private fun ItineraryLeg.Ride.toUpdate(answer: RealTimeAnswer): RideUpdate {
    val positions = calls.withIndex().associate { (index, call) -> call.sequence to index }
    val byPosition = answer.departures.associateBy { positions.getValue(it.stopSequence) }
    val ends = listOf(0, calls.lastIndex)
    return RideUpdate(
        delays = buildMap { byPosition.forEach { (position, call) -> call.delay?.let { put(position, it) } } },
        isCancelled = ends.any { byPosition[it]?.isCancelled == true },
    )
}
