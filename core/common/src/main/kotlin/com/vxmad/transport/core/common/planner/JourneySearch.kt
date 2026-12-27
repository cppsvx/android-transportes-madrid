package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo

/** How far the first and the last stop can be, in a straight line. */
private const val MAX_ACCESS_METRES = 1_000

/** If there is none so near, such as in the countryside. */
private const val MAX_FAR_ACCESS_METRES = 3_000

/** Up to here, going all the way on foot is an option. */
private const val MAX_DIRECT_METRES = 2_000

private const val MAX_RIDES = 5

/** Each search finds the ways to leave after a time. Then another one looks for those that leave later. */
private const val MAX_SEARCHES = 6
private const val MAX_JOURNEYS = 5

/** People do not change once more to arrive a little before. */
private const val SECONDS_WORTH_A_CHANGE = 180

/** Another journey can take twice as long as the best one, and this. More is hours of waiting. */
private const val MAX_EXTRA_SECONDS = 1_800

/** How much later to look for the next journey if this one has no timetable, and so can start at any time. */
private const val UNTIMED_STEP_SECONDS = 600
private const val ONE_MINUTE = 60

/** What to look for. The times are in the seconds of the [TripRuns]. */
class SearchRequest(
    val origin: GeoPoint,
    val destination: GeoPoint,
    /** When to leave or, with [isArrival], when to be there. */
    val time: Int,
    val isArrival: Boolean = false,
    val limits: SearchLimits = SearchLimits(),
)

/** What makes a journey better than another one. */
class SearchLimits(
    /** How far the first and the last stop can be, in a straight line. If there is none, it looks further. */
    val accessMetres: Int = MAX_ACCESS_METRES,
    /** The longest walk between two rides, along the streets. */
    val changeMetres: Int = Int.MAX_VALUE,
    /** Up to here, in a straight line, going all the way on foot is an option. */
    val directMetres: Int = MAX_DIRECT_METRES,
    /** How much time a change has to save to be worth it. */
    val secondsPerChange: Int = SECONDS_WORTH_A_CHANGE,
    /** People get on and off only at the [TransitNetwork.accessibleStops]. */
    val isStepFree: Boolean = false,
)

/** Looks for journeys among some trips. Creating it takes longer than a search. */
class JourneySearch(private val network: TransitNetwork, private val runs: TripRuns, private val hours: OpeningHours) {
    private val forwards by lazy { Direction(isReversed = false) }
    private val backwards by lazy { Direction(isReversed = true) }
    private val accessibleStops by lazy { BooleanArray(network.stops.size) { it in network.accessibleStops } }

    /**
     * The best journeys: first the one that arrives before or, for an arrival, the one that leaves
     * later. Empty if there is no way.
     *
     * It takes a while, so it calls [onStep] several times. It can throw to stop the search.
     */
    fun find(request: SearchRequest, onStep: () -> Unit = {}): List<FoundJourney> {
        val journeys = if (request.isArrival) {
            // In the world where time goes backwards, the journey starts at the destination.
            val ends = ends(from = request.destination, to = request.origin, request.limits)
            backwards.journeys(ends, -request.time, request.limits, onStep).map { it.reversed() }
        } else {
            val ends = ends(from = request.origin, to = request.destination, request.limits)
            forwards.journeys(ends, request.time, request.limits, onStep)
        }
        return journeys.withDirectWalk(request)
    }

    /** The real world, or the one where time goes backwards. */
    private inner class Direction(isReversed: Boolean) {
        private val hours = if (isReversed) this@JourneySearch.hours.reversed else this@JourneySearch.hours
        private val raptor = Raptor(
            lines = network.timedLines(runs, isReversed) + network.untimedPatterns.mapIndexed { index, pattern ->
                UntimedLine(index, if (isReversed) pattern.reversed else pattern)
            },
            walks = network.walks,
            stopCount = network.stops.size,
            hours = hours,
        )

        fun journeys(ends: SearchEnds, time: Int, limits: SearchLimits, onStep: () -> Unit): List<FoundJourney> {
            val found = mutableListOf<FoundJourney>()
            var start = time
            var searches = 0
            do {
                onStep()
                val journeys = raptor.search(ends, start, MAX_RIDES).map { it.withoutEarlyStart(hours) }
                found += journeys
                start = journeys.minOfOrNull { it.nextStart() } ?: start
                searches++
            } while (journeys.isNotEmpty() && searches < MAX_SEARCHES)
            return found.best(limits.secondsPerChange)
        }
    }

    private fun ends(from: GeoPoint, to: GeoPoint, limits: SearchLimits) = SearchEnds(
        access = stopsNear(from, limits),
        egress = stopsNear(to, limits),
        maxChangeMetres = limits.changeMetres,
        allowedStops = if (limits.isStepFree) accessibleStops else null,
    )

    private fun stopsNear(place: GeoPoint, limits: SearchLimits): List<StopWalk> =
        listOf(limits.accessMetres, MAX_ACCESS_METRES, MAX_FAR_ACCESS_METRES)
            .firstNotNullOfOrNull { metres ->
                network.walks.near(place, metres)
                    .filter { !limits.isStepFree || accessibleStops[it.stop] }
                    .ifEmpty { null }
            }
            .orEmpty()

    private fun FoundJourney.nextStart() =
        start + if (legs.any { it is FoundLeg.Ride && it.isTimed }) ONE_MINUTE else UNTIMED_STEP_SECONDS

    /** Adds the way on foot if it is short, and leaves out what takes longer than it. */
    private fun List<FoundJourney>.withDirectWalk(request: SearchRequest): List<FoundJourney> {
        if (request.origin.metresTo(request.destination) > request.limits.directMetres) return this
        val metres = walkingMetres(request.origin, request.destination)
        val start = if (request.isArrival) request.time - walkingSeconds(metres) else request.time
        val walk = FoundJourney(listOf(FoundLeg.Walk(from = null, to = null, metres, start)))
        return listOf(walk) + filter { it.duration < walk.duration }.take(MAX_JOURNEYS - 1)
    }
}

/**
 * The search leaves as soon as possible, and then waits for the first trip of a timetable. This waits
 * at the origin instead.
 */
private fun FoundJourney.withoutEarlyStart(hours: OpeningHours): FoundJourney {
    val moved = legs.toMutableList()
    val fixed = legs.indexOfFirst { it is FoundLeg.Ride && it.isTimed }.takeIf { it >= 0 } ?: legs.lastIndex
    for (index in fixed - 1 downTo 0) {
        val leg = legs[index]
        val hasRideBefore = legs.subList(0, index + 1).any { it is FoundLeg.Ride }
        val later = leg.movedBy(moved[index + 1].start - bufferBefore(legs[index + 1], hasRideBefore) - leg.end)
        val isOpen = leg is FoundLeg.Walk || hours.firstOpenFrom(later.start) == later.start
        if (later.start > leg.start && isOpen) moved[index] = later
    }
    return FoundJourney(moved)
}

/** The time that people need just before [leg], as in [Raptor]. */
private fun bufferBefore(leg: FoundLeg, hasRideBefore: Boolean): Int {
    if (leg !is FoundLeg.Ride) return 0
    return (if (hasRideBefore) CHANGE_SECONDS else 0) + (if (leg.isTimed) 0 else UNTIMED_WAIT_SECONDS)
}

/** Without those that another one beats, the best first. */
private fun List<FoundJourney>.best(secondsPerChange: Int): List<FoundJourney> {
    val different = distinctBy { it.identity() }
    val sorted = different
        .filterIndexed { index, journey ->
            different.withIndex().none { (other, it) ->
                it.beats(journey, secondsPerChange) && (other < index || !journey.beats(it, secondsPerChange))
            }
        }
        .sortedWith(compareBy({ it.end }, { -it.start }))
    val longest = 2 * (sorted.firstOrNull()?.duration ?: 0) + MAX_EXTRA_SECONDS
    return sorted.filterIndexed { index, journey -> index == 0 || journey.duration <= longest }.take(MAX_JOURNEYS)
}

/** Without a timetable, the same journey some minutes later is not another one. */
private fun FoundJourney.identity(): List<Any> {
    val rides = legs.filterIsInstance<FoundLeg.Ride>()
    val stops = rides.map { Triple(it.source, it.board, it.alight) }
    return if (rides.any { it.isTimed }) stops + start + end else stops
}

/** It has the same rides or fewer, and the time that it loses is less than what the changes are worth. */
private fun FoundJourney.beats(other: FoundJourney, secondsPerChange: Int): Boolean {
    val fewerRides = other.rideCount - rideCount
    val lost = (other.start - start).coerceAtLeast(0) + (end - other.end).coerceAtLeast(0)
    return fewerRides >= 0 && lost <= fewerRides * secondsPerChange
}

/** From the world where time goes backwards to the real one. */
private fun FoundJourney.reversed() = FoundJourney(
    legs.reversed().map { leg ->
        when (leg) {
            is FoundLeg.Walk -> FoundLeg.Walk(from = leg.to, to = leg.from, leg.metres, start = -leg.end)
            is FoundLeg.Ride -> leg.reversed()
        }
    },
)

private fun FoundLeg.Ride.reversed(): FoundLeg.Ride {
    // People wait before a ride, and the search did it after it.
    val wait = if (isTimed) 0 else UNTIMED_WAIT_SECONDS
    return FoundLeg.Ride(
        source = source,
        pattern = pattern.reversed,
        tripStart = wait - tripStart,
        board = pattern.size - 1 - alight,
        alight = pattern.size - 1 - board,
    )
}
