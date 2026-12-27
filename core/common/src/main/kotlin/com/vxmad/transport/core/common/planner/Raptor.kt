package com.vxmad.transport.core.common.planner

/** Later than any time of a search. */
private const val NEVER = Int.MAX_VALUE
private const val NONE = -1

/** What people need to get off, find the next stop and not miss it, apart from walking there. */
internal const val CHANGE_SECONDS = 120

/** From the door of a station to the train, in a line without a timetable. */
internal const val UNTIMED_WAIT_SECONDS = 240

/**
 * Where a search starts and ends: the stops that are near both places, and how far they are. Between
 * two rides, nobody walks more than [maxChangeMetres].
 */
internal class SearchEnds(
    val access: List<StopWalk>,
    val egress: List<StopWalk>,
    val maxChangeMetres: Int,
    /** Where people can get on and off, by stop. Null if it is anywhere. */
    private val allowedStops: BooleanArray? = null,
) {
    fun allows(stop: Int): Boolean = allowedStops == null || allowedStops[stop]
}

/**
 * Finds the ways to arrive first with one ride, with two, with three… (the RAPTOR algorithm, by
 * Delling, Pajor and Werneck). Each round adds a ride: it goes once along every line that stops where
 * the previous round arrived.
 */
internal class Raptor(
    private val lines: List<SearchLine>,
    private val walks: WalkGraph,
    private val stopCount: Int,
    /** For the lines without a timetable. */
    private val hours: OpeningHours,
) {
    private val linesByStop = LinesByStop(lines, stopCount)

    /** What a round knows about each stop. */
    private class Round(stopCount: Int) {
        /** When people get off there. */
        val alighted = IntArray(stopCount) { NEVER }

        /** How they arrived: the line, their trip or NONE, its start and the positions of both stops. */
        val line = IntArray(stopCount)
        val trip = IntArray(stopCount)
        val tripStart = IntArray(stopCount)
        val board = IntArray(stopCount)
        val alight = IntArray(stopCount)

        /** When they can board something else there. */
        val ready = IntArray(stopCount) { NEVER }

        /** The stop where they got off before walking there, which can be the same. NONE is the origin. */
        val readyFrom = IntArray(stopCount)
        val readyMetres = IntArray(stopCount)
        val changed = mutableListOf<Int>()
    }

    /** The journeys that leave at [start] or later. Each one arrives before those with fewer rides. */
    fun search(ends: SearchEnds, start: Int, maxRides: Int): List<FoundJourney> = Search(ends, start).run(maxRides)

    private inner class Search(private val ends: SearchEnds, private val start: Int) {
        private val rounds = mutableListOf(Round(stopCount))
        private val bestAlighted = IntArray(stopCount) { NEVER }
        private val bestReady = IntArray(stopCount) { NEVER }
        private var bestEnd = NEVER

        fun run(maxRides: Int): List<FoundJourney> {
            val origin = rounds.first()
            ends.access.forEach { origin.setReady(it.stop, start + walkingSeconds(it.metres), NONE, it.metres) }
            return buildList {
                repeat(maxRides) {
                    val previous = rounds.last()
                    if (previous.changed.isEmpty()) return@buildList
                    val round = Round(stopCount).also { rounds += it }
                    ride(previous, round)
                    arrive(round)?.let { add(journeyTo(it)) }
                    walk(round)
                }
            }
        }

        private fun ride(previous: Round, round: Round) {
            val firstPositions = IntArray(lines.size) { NONE }
            val pending = mutableListOf<Int>()
            previous.changed.forEach { stop ->
                linesByStop.forEachAt(stop) { line, position ->
                    val first = firstPositions[line]
                    if (first == NONE) pending += line
                    if (first == NONE || position < first) firstPositions[line] = position
                }
            }
            pending.forEach { number ->
                when (val line = lines[number]) {
                    is TimedLine -> rideTimed(previous, round, number, line, firstPositions[number])
                    is UntimedLine -> rideUntimed(previous, round, number, line, firstPositions[number])
                }
            }
        }

        private fun rideTimed(previous: Round, round: Round, number: Int, line: TimedLine, first: Int) {
            var trip = line.runs.size
            var board = NONE
            for (position in first until line.stops.size) {
                val stop = line.stops[position]
                if (board != NONE && line.canAlight[position]) {
                    val time = line.arrival(trip, position)
                    if (round.alightAt(stop, time)) {
                        round.saveRide(stop, number, trip, line.start(trip), board, position)
                    }
                }
                val ready = previous.ready[stop]
                if (ready != NEVER && line.canBoard[position]) {
                    val earlier = line.firstTrip(position, ready)
                    if (earlier < trip) {
                        trip = earlier
                        board = position
                    }
                }
            }
        }

        private fun rideUntimed(previous: Round, round: Round, number: Int, line: UntimedLine, first: Int) {
            val pattern = line.pattern
            var tripStart = NEVER
            var board = NONE
            for (position in first until pattern.size) {
                val stop = pattern.stops[position]
                if (board != NONE && pattern.canAlight[position]) {
                    val time = tripStart + pattern.arrivals[position]
                    if (round.alightAt(stop, time)) round.saveRide(stop, number, NONE, tripStart, board, position)
                }
                val ready = previous.ready[stop]
                if (ready != NEVER && pattern.canBoard[position]) {
                    val leaves = hours.firstOpenFrom(ready + UNTIMED_WAIT_SECONDS) ?: continue
                    if (leaves - pattern.departures[position] < tripStart) {
                        tripStart = leaves - pattern.departures[position]
                        board = position
                    }
                }
            }
        }

        /** Returns whether it is worth it: before any other way, and before the best end. */
        private fun Round.alightAt(stop: Int, time: Int): Boolean {
            if (time >= bestAlighted[stop] || time >= bestEnd || !ends.allows(stop)) return false
            if (alighted[stop] == NEVER) changed += stop
            alighted[stop] = time
            bestAlighted[stop] = time
            return true
        }

        @Suppress("LongParameterList") // An object for each one would be too slow.
        private fun Round.saveRide(stop: Int, line: Int, trip: Int, tripStart: Int, board: Int, alight: Int) {
            this.line[stop] = line
            this.trip[stop] = trip
            this.tripStart[stop] = tripStart
            this.board[stop] = board
            this.alight[stop] = alight
        }

        /** The walk to the destination that ends before those of the other rounds. Null if there is none. */
        private fun arrive(round: Round): StopWalk? {
            var best: StopWalk? = null
            ends.egress.forEach {
                val alighted = round.alighted[it.stop]
                if (alighted != NEVER && alighted + walkingSeconds(it.metres) < bestEnd) {
                    bestEnd = alighted + walkingSeconds(it.metres)
                    best = it
                }
            }
            return best
        }

        /** From where people got off to the stops where they can go on. */
        private fun walk(round: Round) {
            val alightedAt = round.changed.toIntArray()
            round.changed.clear()
            alightedAt.forEach { stop ->
                val time = round.alighted[stop] + CHANGE_SECONDS
                round.setReady(stop, time, stop, metres = 0)
                walks.forEachFrom(stop) { other, metres ->
                    if (metres <= ends.maxChangeMetres) {
                        round.setReady(other, time + walkingSeconds(metres), stop, metres)
                    }
                }
            }
        }

        private fun Round.setReady(stop: Int, time: Int, from: Int, metres: Int) {
            if (time >= bestReady[stop] || time >= bestEnd || !ends.allows(stop)) return
            if (ready[stop] == NEVER) changed += stop
            ready[stop] = time
            bestReady[stop] = time
            readyFrom[stop] = from
            readyMetres[stop] = metres
        }

        /** Follows the rides of the last round back to the origin. */
        private fun journeyTo(end: StopWalk): FoundJourney {
            val legs = ArrayDeque<FoundLeg>()
            var stop = end.stop
            for (number in rounds.lastIndex downTo 1) {
                val ride = rounds[number].rideTo(stop)
                if (legs.isEmpty()) {
                    if (end.metres > 0) legs += FoundLeg.Walk(stop, null, end.metres, ride.end)
                }
                legs.addFirst(ride)
                val boardedAt = ride.pattern.stops[ride.board]
                val previous = rounds[number - 1]
                val metres = previous.readyMetres[boardedAt]
                val from = previous.readyFrom[boardedAt].takeIf { it != NONE }
                if (metres > 0) {
                    val walkStart = if (from == null) start else previous.alighted[from]
                    legs.addFirst(FoundLeg.Walk(from, boardedAt, metres, walkStart))
                }
                if (from != null) stop = from
            }
            return FoundJourney(legs)
        }

        private fun Round.rideTo(stop: Int): FoundLeg.Ride {
            val (source, pattern) = when (val line = lines[line[stop]]) {
                is TimedLine -> RideSource.Timed(line.runs[trip[stop]]) to line.pattern(trip[stop])
                is UntimedLine -> RideSource.Untimed(line.index) to line.pattern
            }
            return FoundLeg.Ride(source, pattern, tripStart[stop], board[stop], alight[stop])
        }
    }
}
