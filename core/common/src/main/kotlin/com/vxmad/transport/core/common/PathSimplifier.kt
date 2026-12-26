package com.vxmad.transport.core.common

import kotlin.math.cos
import kotlin.math.pow

private const val EARTH_CIRCUMFERENCE_METRES = 40_075_016.686
private const val DEGREES_IN_CIRCLE = 360

/** At zoom 0 the map shows the whole world in a square of this side. It is that of MapLibre. */
private const val WORLD_SIZE_DP = 512
private const val TOLERANCE_DP = 0.5

/**
 * The path without the points that cannot be noticed on the map at [zoom]: it moves half a dp at
 * most. Seen from closer than [zoom], the difference shows.
 */
fun List<GeoPoint>.simplifiedForZoom(zoom: Double): List<GeoPoint> {
    if (isEmpty()) return this
    val metresPerDp = EARTH_CIRCUMFERENCE_METRES * first().parallelScale() / (WORLD_SIZE_DP * 2.0.pow(zoom))
    return simplified(toleranceMetres = TOLERANCE_DP * metresPerDp)
}

/**
 * The path with fewer points (Douglas-Peucker). It keeps the first and the last one, and none of
 * those that it leaves out is further than [toleranceMetres] from the new path.
 */
fun List<GeoPoint>.simplified(toleranceMetres: Double): List<GeoPoint> {
    if (size <= 2) return this
    val path = FlatPath(this)
    val isKept = BooleanArray(size)
    isKept[0] = true
    isKept[lastIndex] = true
    // A list of pending parts and not recursion, which could be as deep as the points of the path.
    val pending = ArrayDeque(listOf(0..lastIndex))
    while (pending.isNotEmpty()) {
        val part = pending.removeLast()
        val farthest = path.farthestFromLine(part, toleranceMetres) ?: continue
        isKept[farthest] = true
        pending += part.first..farthest
        pending += farthest..part.last
    }
    return filterIndexed { index, _ -> isKept[index] }
}

/** How long a degree of longitude is here, compared with one at the equator. */
private fun GeoPoint.parallelScale() = cos(Math.toRadians(latitude))

/** The points in metres on a plane, which is precise enough for paths the size of a region. */
private class FlatPath(points: List<GeoPoint>) {
    private val metresPerDegree = EARTH_CIRCUMFERENCE_METRES / DEGREES_IN_CIRCLE
    private val parallelScale = points.first().parallelScale()
    private val x = DoubleArray(points.size) { points[it].longitude * metresPerDegree * parallelScale }
    private val y = DoubleArray(points.size) { points[it].latitude * metresPerDegree }

    /**
     * The point of [part] that is farthest from the straight line between its ends, or null if
     * none is further than [tolerance].
     */
    fun farthestFromLine(part: IntRange, tolerance: Double): Int? {
        var farthest: Int? = null
        var longest = tolerance * tolerance
        for (index in part.first + 1 until part.last) {
            val distance = squaredDistance(index, part.first, part.last)
            if (distance > longest) {
                longest = distance
                farthest = index
            }
        }
        return farthest
    }

    /** From a point to a segment. It does not go on after its ends, because a path can turn back. */
    private fun squaredDistance(point: Int, start: Int, end: Int): Double {
        val lineX = x[end] - x[start]
        val lineY = y[end] - y[start]
        val squaredLength = lineX * lineX + lineY * lineY
        // The ends are the same place in a circular line.
        val nearest = if (squaredLength == 0.0) {
            0.0
        } else {
            (((x[point] - x[start]) * lineX + (y[point] - y[start]) * lineY) / squaredLength).coerceIn(0.0, 1.0)
        }
        val differenceX = x[point] - (x[start] + nearest * lineX)
        val differenceY = y[point] - (y[start] + nearest * lineY)
        return differenceX * differenceX + differenceY * differenceY
    }
}
