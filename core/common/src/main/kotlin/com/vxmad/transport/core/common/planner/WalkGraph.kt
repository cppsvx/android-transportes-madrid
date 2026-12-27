package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The streets are longer than a straight line. There is no map of them in the app, so it is an estimate. */
private const val STREET_DETOUR = 1.3

/** 4.3 km/h. */
private const val WALKING_METRES_PER_SECOND = 1.2

/** The longest walk between two rides, in a straight line. */
internal const val MAX_CHANGE_METRES = 400

private const val METRES_PER_DEGREE = 111_195.0
private const val INITIAL_CAPACITY = 1024

/** From a stop to a place, or from the place to the stop. */
internal class StopWalk(val stop: Int, val metres: Int)

/** About how many metres there are on foot between two places. */
fun walkingMetres(from: GeoPoint, to: GeoPoint): Int = (from.metresTo(to) * STREET_DETOUR).roundToInt()

/** How long it takes to walk [metres]. */
fun walkingSeconds(metres: Int): Int = ceil(metres / WALKING_METRES_PER_SECOND).toInt()

/** Which stops are close enough to walk between them. */
internal class WalkGraph(private val places: List<GeoPoint>) {
    /** A plane is precise enough for a region, and much faster than the formula for a sphere. */
    private val metresPerDegreeEast =
        METRES_PER_DEGREE * cos(Math.toRadians(places.firstOrNull()?.latitude ?: 0.0))
    private val x = DoubleArray(places.size) { places[it].longitude * metresPerDegreeEast }
    private val y = DoubleArray(places.size) { places[it].latitude * METRES_PER_DEGREE }
    private val cells: Map<Pair<Int, Int>, List<Int>> = places.indices.groupBy { cellOf(x[it]) to cellOf(y[it]) }

    /** The walks from a stop are those from its position in this array to the next one. */
    private val firstWalks = IntArray(places.size + 1)
    private var targets = IntArray(INITIAL_CAPACITY)
    private var lengths = IntArray(INITIAL_CAPACITY)

    init {
        var count = 0
        for (stop in places.indices) {
            forEachNear(x[stop], y[stop], MAX_CHANGE_METRES) { other, metres ->
                if (other != stop) {
                    if (count == targets.size) {
                        targets = targets.copyOf(count * 2)
                        lengths = lengths.copyOf(count * 2)
                    }
                    targets[count] = other
                    lengths[count] = (metres * STREET_DETOUR).roundToInt()
                    count++
                }
            }
            firstWalks[stop + 1] = count
        }
        targets = targets.copyOf(count)
        lengths = lengths.copyOf(count)
    }

    /** Every stop that can be reached from [stop] on foot, with the metres of the walk. */
    inline fun forEachFrom(stop: Int, action: (other: Int, metres: Int) -> Unit) {
        for (index in firstWalks[stop] until firstWalks[stop + 1]) action(targets[index], lengths[index])
    }

    /** The stops up to [radiusMetres] from [place], in a straight line. */
    fun near(place: GeoPoint, radiusMetres: Int): List<StopWalk> = buildList {
        val centreX = place.longitude * metresPerDegreeEast
        val centreY = place.latitude * METRES_PER_DEGREE
        forEachNear(centreX, centreY, radiusMetres) { stop, metres ->
            add(StopWalk(stop, (metres * STREET_DETOUR).roundToInt()))
        }
    }

    private inline fun forEachNear(
        centreX: Double,
        centreY: Double,
        radius: Int,
        action: (stop: Int, metres: Double) -> Unit,
    ) {
        for (cellX in cellOf(centreX - radius)..cellOf(centreX + radius)) {
            for (cellY in cellOf(centreY - radius)..cellOf(centreY + radius)) {
                cells[cellX to cellY]?.forEach { stop ->
                    val east = x[stop] - centreX
                    val north = y[stop] - centreY
                    val metres = sqrt(east * east + north * north)
                    if (metres <= radius) action(stop, metres)
                }
            }
        }
    }

    private fun cellOf(metres: Double) = floor(metres / MAX_CHANGE_METRES).toInt()
}
