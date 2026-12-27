package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.RealTimeState
import kotlin.time.Duration
import kotlin.time.Instant

/** What the real time says of a ride. */
data class RideUpdate(
    /** By the position in [ItineraryLeg.Ride.calls]. The stops that are not here are not known. */
    val delays: Map<Int, Duration>,
    /** The trip does not run, or it does not stop where the user gets on or off. */
    val isCancelled: Boolean = false,
)

enum class LegProblem {
    /** The vehicle does not come. */
    CANCELLED,

    /** The user arrives after the vehicle leaves. */
    MISSED,
}

/** A leg as it was planned, and as it is expected now. */
data class LiveLeg(
    val planned: ItineraryLeg,
    val expected: ItineraryLeg = planned,
    /** The operator says when the vehicle passes. Without it, [expected] can still be later because of other legs. */
    val isLive: Boolean = false,
    val problem: LegProblem? = null,
)

data class LiveItinerary(
    /** After one with a problem, the others are as planned, because nobody knows what happens then. */
    val legs: List<LiveLeg>,
    val realTime: RealTimeState = RealTimeState.UNSUPPORTED,
    /** When the operator made its predictions. Null unless [realTime] is [RealTimeState.LIVE]. */
    val updatedAt: Instant? = null,
) {
    val planned: Itinerary get() = Itinerary(legs.map { it.planned })
    val expected: Itinerary get() = Itinerary(legs.map { it.expected })

    /** The first one, which stops the journey. */
    val problem: LegProblem? get() = legs.firstNotNullOfOrNull { it.problem }
}

/**
 * The legs with their [updates], by their position. A delay moves the walks that come after it, and the
 * lines without a timetable, whose next vehicle is as good as any. It cannot move the others: if the user
 * arrives late to one, it is missed.
 */
fun Itinerary.withUpdates(updates: Map<Int, RideUpdate>): List<LiveLeg> {
    // If the first vehicle leaves early, the user has to leave early too. If it is late, they can still go.
    val firstRide = legs.indexOfFirst { it is ItineraryLeg.Ride }
    var delay = updates[firstRide]?.delayAt(0)?.coerceAtMost(Duration.ZERO) ?: Duration.ZERO
    var hasProblem = false
    var ready: Instant? = null
    return legs.mapIndexed { index, leg ->
        val live = when {
            hasProblem -> LiveLeg(leg)
            leg is ItineraryLeg.Walk -> LiveLeg(leg, leg.copy(start = leg.start + delay, end = leg.end + delay))
            leg is ItineraryLeg.Ride && leg.isEstimated -> LiveLeg(leg, leg.movedBy { delay })
            else -> (leg as ItineraryLeg.Ride).withUpdate(updates[index], ready)
        }
        hasProblem = hasProblem || live.problem != null
        delay = live.expected.end - leg.end
        ready = live.expected.end
        live
    }
}

/** [ready] is when the user is at the stop. Null if they start there. */
private fun ItineraryLeg.Ride.withUpdate(update: RideUpdate?, ready: Instant?): LiveLeg {
    if (update?.isCancelled == true) return LiveLeg(this, isLive = true, problem = LegProblem.CANCELLED)
    val isLive = update != null && update.delays.isNotEmpty()
    val expected = if (update != null) movedBy { update.delayAt(it) ?: Duration.ZERO } else this
    val isMissed = ready != null && ready > expected.start
    return LiveLeg(this, expected, isLive, LegProblem.MISSED.takeIf { isMissed })
}

/** The delay at a stop is that of the next ones until another says something else, as in GTFS-RT. */
private fun RideUpdate.delayAt(position: Int): Duration? {
    val known = delays.keys.filter { it <= position }.maxOrNull() ?: delays.keys.minOrNull()
    return known?.let(delays::getValue)
}

private fun ItineraryLeg.Ride.movedBy(delayAt: (position: Int) -> Duration): ItineraryLeg.Ride {
    // Two predictions can contradict each other, but the time never goes back.
    var last = Instant.DISTANT_PAST
    fun next(time: Instant) = maxOf(time, last).also { last = it }
    return copy(
        calls = calls.mapIndexed { position, call ->
            val delay = delayAt(position)
            call.copy(arrival = next(call.arrival + delay), departure = next(call.departure + delay))
        },
    )
}
