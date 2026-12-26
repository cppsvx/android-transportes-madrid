package com.vxmad.transport.core.network.emt

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.ScheduledDeparture
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.text.Normalizer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** A bus further than this from every departure of the timetable is an added one. */
private val maxDifference = 15.minutes

private val accents = Regex("\\p{M}+")
private val separators = Regex("[^A-Z0-9]+")

/**
 * Joins the buses that EMT expects at a stop with its timetable.
 *
 * EMT gives the line and the destination of each bus, but not its trip. Each bus takes the nearest
 * departure of its line, in order, so the delay is approximate. The other departures until the
 * last expected bus are left out: EMT would have said that they are coming.
 *
 * [routes] has every line by its name, for the buses that are not in the timetable.
 */
class EmtArrivalMatcher(private val routes: Map<String, Route>, private val timeZone: TimeZone) {
    fun match(arrivals: List<EmtArrival>, scheduled: List<ScheduledDeparture>): List<LiveDeparture> {
        val directions = scheduled.mapTo(HashSet()) { it.direction }
        // A bus with an unknown destination, such as one that ends before, can be of any direction
        // of its line, so it chooses the last.
        val (known, unknown) = arrivals.partition { it.direction in directions }
        var remaining = scheduled.sortedBy { it.time }
        val live = mutableListOf<LiveDeparture>()

        fun matchGroup(buses: List<EmtArrival>, isCandidate: (ScheduledDeparture) -> Boolean) {
            val (candidates, others) = remaining.partition(isCandidate)
            val group = matchInOrder(buses.sortedBy { it.time }, candidates)
            live += group.live
            remaining = others + group.later
        }
        known.groupBy { it.direction }.forEach { (direction, buses) -> matchGroup(buses) { it.direction == direction } }
        unknown.groupBy { it.line }.forEach { (line, buses) -> matchGroup(buses) { it.route.shortName == line } }
        return live + remaining.map(LiveDeparture::of)
    }

    private class Group(val live: List<LiveDeparture>, val later: List<ScheduledDeparture>)

    /** Both lists are of one line, by time. */
    private fun matchInOrder(buses: List<EmtArrival>, candidates: List<ScheduledDeparture>): Group {
        var next = 0
        val live = buses.map { bus ->
            val nearest = (next until candidates.size).minByOrNull { candidates[it].differenceTo(bus) }
                ?.takeIf { candidates[it].differenceTo(bus) <= maxDifference }
            if (nearest == null) {
                added(bus)
            } else {
                next = nearest + 1
                candidates[nearest].expectedAs(bus)
            }
        }
        val lastTime = buses.last().time
        return Group(live, candidates.drop(next).filter { it.time > lastTime })
    }

    /** If the destinations are different, the one of the bus is what people will see on it. */
    private fun ScheduledDeparture.expectedAs(bus: EmtArrival): LiveDeparture {
        val isSameDestination = direction == bus.direction || bus.destination.isBlank()
        return LiveDeparture.of(this)
            .copy(predicted = bus.time, destination = if (isSameDestination) destination else bus.destination)
    }

    private fun added(bus: EmtArrival) = LiveDeparture(
        // EMT gives no identifier. Two buses of a line cannot arrive at the same second.
        tripId = "${bus.line}-${bus.time.epochSeconds}",
        serviceDay = bus.time.toLocalDateTime(timeZone).date,
        route = routes[bus.line],
        destination = bus.destination,
        directionId = null,
        stopSequence = null,
        scheduled = null,
        predicted = bus.time,
        isCancelled = false,
    )

    private fun ScheduledDeparture.differenceTo(bus: EmtArrival): Duration = (time - bus.time).absoluteValue
}

private val EmtArrival.direction get() = line to destination.simplified()

private val ScheduledDeparture.direction get() = route.shortName.orEmpty() to destination.orEmpty().simplified()

/** EMT writes `PLAZA ESPAÑA` in one place and `Plaza España` in another. */
private fun String.simplified(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(accents, "").uppercase().replace(separators, " ").trim()
