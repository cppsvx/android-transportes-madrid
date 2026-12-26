package com.vxmad.transport.core.common

import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * A departure with what real time says about it. At least one of [scheduled] and [predicted] is
 * there.
 */
data class LiveDeparture(
    val tripId: String,
    /** The day the trip belongs to, as in [ScheduledDeparture]. */
    val serviceDay: LocalDate,
    /** Null if the trip was added and does not say its line. */
    val route: Route?,
    val destination: String?,
    val directionId: Int?,
    /** Null if the trip was added. */
    val stopSequence: Int?,
    /** Null if the trip was added: it is not in the timetable. */
    val scheduled: Instant?,
    /** Null if real time says nothing about the trip. Do not show [scheduled] as live then. */
    val predicted: Instant?,
    /** The trip does not run, or it does not stop here. */
    val isCancelled: Boolean,
) {
    init {
        require(scheduled != null || predicted != null) { "The departure of $tripId has no time" }
    }

    /** The best time that is known. */
    val time: Instant get() = predicted ?: checkNotNull(scheduled)

    /** Negative if it leaves early. Null if it is not known. */
    val delay: Duration? get() = if (scheduled != null && predicted != null) predicted - scheduled else null

    companion object {
        /** A departure that real time says nothing about. */
        fun of(departure: ScheduledDeparture) = LiveDeparture(
            tripId = departure.tripId,
            serviceDay = departure.serviceDay,
            route = departure.route,
            destination = departure.destination,
            directionId = departure.directionId,
            stopSequence = departure.stopSequence,
            scheduled = departure.time,
            predicted = null,
            isCancelled = false,
        )
    }
}

enum class RealTimeState {
    /** The operator gives no real time that the app can use, so there are only scheduled times. */
    UNSUPPORTED,

    /** It was asked for. Until it arrives there are only scheduled times. */
    LOADING,
    LIVE,

    /** There is no connection, or the operator's data is old. There are only scheduled times. */
    UNAVAILABLE,
}

/** The next departures from a stop, by [LiveDeparture.time]. */
data class LiveDepartures(
    val departures: List<LiveDeparture>,
    val realTime: RealTimeState,
    /** When the operator made its predictions. Null unless [realTime] is [RealTimeState.LIVE]. */
    val updatedAt: Instant? = null,
)
