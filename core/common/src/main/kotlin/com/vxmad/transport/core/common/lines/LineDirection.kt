package com.vxmad.transport.core.common.lines

import kotlin.math.sign

/** A stop with this part of the departures of the busiest one is as good as it to describe the line. */
private const val BUSY_ENOUGH = 0.9

/** A line in one direction. */
class LineDirection internal constructor(
    /** The one of the feed. If the feed gives none, 0 and 1 in an order that does not change with the trips. */
    val id: Int,
    internal val trips: List<LineTrip>,
) {
    /** The different ways of the line, the most used first. There is at least one. */
    val branches: List<LineBranch> = findBranches(trips)

    /** Where people can get on. The end of the line is not there. */
    val boardableStopIds: Set<String>

    /**
     * The first stop of the main branch where almost every trip can be taken. It is not always the
     * first one of all: on some lines most trips start later.
     */
    val mainStopId: String

    init {
        val departures = trips
            .flatMap { trip -> trip.pattern.calls.filter { it.isBoardable }.map { it.stopId } }
            .groupingBy { it }
            .eachCount()
        boardableStopIds = departures.keys
        val stopIds = branches.first().stopIds
        val most = stopIds.maxOf { departures[it] ?: 0 }
        mainStopId = stopIds.first { (departures[it] ?: 0) >= most * BUSY_ENOUGH }
    }
}

/**
 * The stops of a way of the line, in order. A stop can be there twice, if the line makes a loop.
 * Some trips make only a part of it, or skip stops.
 */
data class LineBranch(
    val stopIds: List<String>,
    /** The path that most of its whole trips follow. Null if the operator does not say. */
    val pathKey: Long? = null,
)

/** Puts together the trips of a line, which can be those of several routes, by direction. */
fun lineDirections(trips: List<LineTrip>): List<LineDirection> {
    // Renfe has some "trips" with only one stop.
    val realTrips = trips.filter { it.pattern.calls.size > 1 }
    val byDirection = if (realTrips.all { it.directionId != null }) {
        realTrips.groupBy { checkNotNull(it.directionId) }
    } else {
        val directions = inferDirections(realTrips.stopOrders())
        realTrips.groupBy { directions.getValue(it.pattern.stopIds) }
    }
    return byDirection.toSortedMap().map { (id, directionTrips) -> LineDirection(id, directionTrips) }
}

/** The different sequences of stops, the most used first. */
private fun List<LineTrip>.stopOrders(): List<List<String>> =
    groupingBy { it.pattern.stopIds }.eachCount().entries
        // The names only decide a tie, so that the result is always the same.
        .sortedWith(compareByDescending<Map.Entry<List<String>, Int>> { it.value }.thenBy { it.key.joinToString() })
        .map { it.key }

/**
 * Leaves out the sequences that are a part of a longer one: short trips, and those that skip stops.
 *
 * Those with the same stops in another order are one too. A circular line has a sequence for each
 * place where its trips start.
 */
private fun findBranches(trips: List<LineTrip>): List<LineBranch> {
    val orders = trips.stopOrders()
    val longest = mutableListOf<List<String>>()
    // The sort is stable: if two are as long, the most used one goes first.
    orders.sortedByDescending { it.size }.forEach { order ->
        val isKnown = longest.any { order.isPartOf(it) || order.toSet() == it.toSet() }
        if (!isKnown) longest += order
    }
    val tripCounts = trips.groupingBy { it.pattern.stopIds }.eachCount()
    return longest
        .sortedByDescending { branch -> tripCounts.filterKeys { it.isPartOf(branch) }.values.sum() }
        .map { LineBranch(it, pathKey = trips.mostUsedPath(it)) }
}

/** Only of the trips with all the [stopIds]: the path of a short one does not reach the ends. */
private fun List<LineTrip>.mostUsedPath(stopIds: List<String>): Long? =
    filter { it.pattern.stopIds == stopIds }
        .mapNotNull { it.pathKey }
        .groupingBy { it }
        .eachCount()
        .entries
        // The keys only decide a tie, so that the result is always the same.
        .minWithOrNull(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenBy { it.key })
        ?.key

/** Whether [whole] has these stops in the same order, maybe with others in between. */
private fun List<String>.isPartOf(whole: List<String>): Boolean {
    var next = 0
    whole.forEach { if (next < size && it == this[next]) next++ }
    return next == size
}

/**
 * Finds the direction of each sequence when the feed does not say it, as with Renfe. The most used
 * one sets a direction, and the others go with it or against it depending on the order of the stops
 * that they share.
 */
private fun inferDirections(orders: List<List<String>>): Map<List<String>, Int> {
    val groups = List(2) { mutableListOf<List<String>>() }
    var pending = orders
    while (pending.isNotEmpty()) {
        val undecided = pending.filter { order ->
            val agreement = groups[0].sumOf { order.agreementWith(it) } - groups[1].sumOf { order.agreementWith(it) }
            if (agreement != 0) groups[if (agreement > 0) 0 else 1] += order
            agreement == 0
        }
        // Nothing to compare with: the first sequence, or a part of the line that is apart from the others.
        if (undecided.size == pending.size) groups[0] += undecided.first()
        pending = undecided.filterNot { it in groups[0] }
    }
    // Which direction is the most used can change with each timetable, but its first stop does not.
    return groups.filter { it.isNotEmpty() }
        .sortedBy { it.first().first() }
        .flatMapIndexed { id, group -> group.map { it to id } }
        .toMap()
}

/** Positive if both go the same way, negative if they go opposite ways, and 0 if it cannot be known. */
private fun List<String>.agreementWith(other: List<String>): Int {
    val positions = other.withIndex().associate { (index, stopId) -> stopId to index }
    val shared = mapIndexedNotNull { index, stopId -> positions[stopId]?.let { index to it } }
    // One that ends where the other starts goes on with it. If both end there, they come from opposite sides.
    shared.singleOrNull()?.let { (here, there) -> return -sideOf(here) * other.sideOf(there) }
    return shared.zipWithNext { (_, a), (_, b) -> (b - a).sign }.sum()
}

/** -1 in the first half, 1 in the second one, and 0 in the middle. */
private fun List<String>.sideOf(index: Int): Int = (index - (lastIndex - index)).sign
