package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import kotlin.time.Instant

/** A way to go from one place to another. It has at least one leg. */
data class Itinerary(val legs: List<ItineraryLeg>) {
    val start: Instant get() = legs.first().start
    val end: Instant get() = legs.last().end
    val duration: Duration get() = end - start
    val rides: List<ItineraryLeg.Ride> get() = legs.filterIsInstance<ItineraryLeg.Ride>()
    val changes: Int get() = (rides.size - 1).coerceAtLeast(0)
    val walkingMetres: Int get() = legs.sumOf { (it as? ItineraryLeg.Walk)?.metres ?: 0 }
    val modes: Set<TransportMode> get() = rides.mapTo(LinkedHashSet()) { it.route.mode }
}

sealed interface ItineraryLeg {
    val start: Instant
    val end: Instant

    /** [from] is null at the origin, and [to] at the destination. */
    data class Walk(
        val from: Stop?,
        val to: Stop?,
        /** An estimate: the app does not know the streets. */
        val metres: Int,
        override val start: Instant,
        override val end: Instant,
    ) : ItineraryLeg

    data class Ride(
        val route: Route,
        /** What the vehicle shows, or the name of its last stop. */
        val destination: String?,
        val directionId: Int?,
        /** From where people get on to where they get off. There are at least two. */
        val calls: List<StopCall>,
        /** Null if the line has no timetable. Then its times are only an estimate. */
        val trip: TripRef?,
        /** The path of the whole trip. Null if the operator does not say. */
        val pathKey: Long? = null,
    ) : ItineraryLeg {
        override val start: Instant get() = calls.first().departure
        override val end: Instant get() = calls.last().arrival
        val isEstimated: Boolean get() = trip == null
    }
}

/** When a vehicle is at a stop. */
data class StopCall(
    val stop: Stop,
    val arrival: Instant,
    val departure: Instant,
    /** The position of the stop in the trip, as in the feed. Null if the line has no timetable. */
    val sequence: Int?,
)

/** What identifies a trip on a day, for the real time. */
data class TripRef(val tripId: String, val serviceDay: LocalDate)
