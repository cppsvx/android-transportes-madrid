package com.vxmad.transport.core.data.planner

import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.FoundJourney
import com.vxmad.transport.core.common.planner.FoundLeg
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.RideSource
import com.vxmad.transport.core.common.planner.StopCall
import com.vxmad.transport.core.common.planner.TripRef
import com.vxmad.transport.core.data.cache.PlannerDao
import com.vxmad.transport.core.data.toRoute
import com.vxmad.transport.core.data.toStop
import com.vxmad.transport.core.feeds.KEYS_PER_SNAPSHOT
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.TripEntity
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** SQLite accepts at most 999 parameters. */
private const val MAX_KEYS = 900

/** What the tables have about some journeys, by key. */
internal class JourneyRows(
    val trips: Map<Long, TripEntity>,
    val routes: Map<Long, RouteEntity>,
    val stops: Map<Long, StopEntity>,
    /** The positions of the stops in the feed, by the number of the pattern. */
    val sequences: Map<Int, List<Int>>,
)

/** Reads what [journeys] need. In a transaction, because an import deletes the old rows. */
internal suspend fun PlannerDao.readRows(
    timetable: PlannerTimetable,
    runs: RunsInPeriod,
    journeys: List<FoundJourney>,
): JourneyRows {
    val rides = journeys.flatMap { it.legs }.filterIsInstance<FoundLeg.Ride>()
    val trips = rides.mapTo(HashSet()) { timetable.tripKey(it.source, runs) }
        .chunked(MAX_KEYS).flatMap { findTripsWith(it) }
    val stopKeys = trips.mapTo(HashSet()) { it.lastStopKey }
    rides.forEach { ride ->
        ride.pattern.stops.slice(ride.board..ride.alight).mapTo(stopKeys) { timetable.stopKeys[it] }
    }
    val patterns = rides.mapNotNullTo(HashSet()) { ride ->
        (ride.source as? RideSource.Timed)?.let { runs.pattern(it.run) }
    }
    return JourneyRows(
        trips = trips.associateBy { it.key },
        routes = trips.mapTo(HashSet()) { it.routeKey }
            .chunked(MAX_KEYS).flatMap { findRoutesWith(it) }.associateBy { it.key },
        stops = stopKeys.chunked(MAX_KEYS).flatMap { findStopsWith(it) }.associateBy { it.key },
        sequences = patterns.associateWith { pattern ->
            val first = timetable.firstCallKeys[pattern]
            val size = timetable.network.patterns[pattern].size
            findCalls(first, first + size - 1, size).map { it.sequence }
        },
    )
}

private fun PlannerTimetable.tripKey(source: RideSource, runs: RunsInPeriod) = when (source) {
    is RideSource.Timed -> runs.tripKey(source.run)
    is RideSource.Untimed -> untimedTripKeys[source.line]
}

/** The mode of the row with [key], whatever its table is. */
internal fun PlannerTimetable.modeOf(key: Long): TransportMode =
    snapshots.entries.first { it.value == key / KEYS_PER_SNAPSHOT }.key

/** Turns the numbers of the search into stops, lines and times. The seconds count from [origin]. */
internal class ItineraryBuilder(
    private val timetable: PlannerTimetable,
    private val runs: RunsInPeriod,
    private val rows: JourneyRows,
    private val nightRoutes: Set<Long>,
    private val origin: Instant,
) {
    fun build(journey: FoundJourney) = Itinerary(
        journey.legs.map { leg ->
            when (leg) {
                is FoundLeg.Walk -> ItineraryLeg.Walk(
                    from = leg.from?.let(::stop),
                    to = leg.to?.let(::stop),
                    metres = leg.metres,
                    start = origin + leg.start.seconds,
                    end = origin + leg.end.seconds,
                )

                is FoundLeg.Ride -> build(leg)
            }
        },
    )

    private fun build(ride: FoundLeg.Ride): ItineraryLeg.Ride {
        val trip = rows.trips.getValue(timetable.tripKey(ride.source, runs))
        val timed = ride.source as? RideSource.Timed
        val pattern = ride.pattern
        val sequences = timed?.let { rows.sequences.getValue(runs.pattern(it.run)) }
        val isCircular = pattern.stops.first() == pattern.stops.last()
        return ItineraryLeg.Ride(
            route = rows.routes.getValue(trip.routeKey)
                .toRoute(timetable.modeOf(trip.key), isNight = trip.routeKey in nightRoutes),
            // The end of a circular line does not say which way it goes. Its next stop does.
            destination = trip.headsign
                ?: if (isCircular) stop(pattern.stops[ride.board + 1]).name else rows.stops[trip.lastStopKey]?.name,
            directionId = trip.directionId,
            calls = (ride.board..ride.alight)
                // The others are there, but the feed does not say when.
                .filter { pattern.canBoard[it] || pattern.canAlight[it] }
                .map { position ->
                    StopCall(
                        stop = stop(pattern.stops[position]),
                        arrival = origin + (ride.tripStart + pattern.arrivals[position]).seconds,
                        departure = origin + (ride.tripStart + pattern.departures[position]).seconds,
                        sequence = sequences?.get(position),
                    )
                },
            trip = timed?.let { TripRef(trip.tripId, runs.serviceDay(it.run)) },
            pathKey = trip.shapeKey,
        )
    }

    private fun stop(number: Int): Stop {
        val key = timetable.stopKeys[number]
        return rows.stops.getValue(key).toStop(timetable.modeOf(key))
    }
}
