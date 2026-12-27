package com.vxmad.transport.core.common.planner

/** A way to go, in the seconds and the numbers of the [TransitNetwork] and the [TripRuns]. */
class FoundJourney(val legs: List<FoundLeg>) {
    val start: Int get() = legs.first().start
    val end: Int get() = legs.last().end
    val duration: Int get() = end - start
    val rideCount: Int get() = legs.count { it is FoundLeg.Ride }
}

sealed interface FoundLeg {
    val start: Int
    val end: Int

    /** [from] is null for the origin, and [to] for the destination. */
    class Walk(val from: Int?, val to: Int?, val metres: Int, override val start: Int) : FoundLeg {
        override val end: Int get() = start + walkingSeconds(metres)
    }

    class Ride(
        val source: RideSource,
        val pattern: StopPattern,
        /** When the trip starts, at the first stop of [pattern]. */
        val tripStart: Int,
        /** Positions in [pattern]. */
        val board: Int,
        val alight: Int,
    ) : FoundLeg {
        override val start: Int get() = tripStart + pattern.departures[board]
        override val end: Int get() = tripStart + pattern.arrivals[alight]
        val isTimed: Boolean get() = source is RideSource.Timed
    }
}

/** What people ride. */
sealed interface RideSource {
    /** The number of a trip in the [TripRuns]. */
    data class Timed(val run: Int) : RideSource

    /** The number of a line in [TransitNetwork.untimedPatterns]. */
    data class Untimed(val line: Int) : RideSource
}

internal fun FoundLeg.movedBy(seconds: Int): FoundLeg = when (this) {
    is FoundLeg.Walk -> FoundLeg.Walk(from, to, metres, start + seconds)
    is FoundLeg.Ride -> FoundLeg.Ride(source, pattern, tripStart + seconds, board, alight)
}
