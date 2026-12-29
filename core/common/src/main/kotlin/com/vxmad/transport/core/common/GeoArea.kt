package com.vxmad.transport.core.common

import kotlin.math.cos

private const val KILOMETRES_PER_DEGREE = 111.195

/** A rectangle of the map, in degrees. */
data class GeoArea(val south: Double, val west: Double, val north: Double, val east: Double) {
    /** The same area with [kilometres] more on each side. */
    fun grownBy(kilometres: Double): GeoArea {
        val degreesNorth = kilometres / KILOMETRES_PER_DEGREE
        val degreesEast = degreesNorth / cos(Math.toRadians((south + north) / 2))
        return GeoArea(south - degreesNorth, west - degreesEast, north + degreesNorth, east + degreesEast)
    }

    /** Whether they share a part. */
    fun overlaps(other: GeoArea): Boolean =
        south <= other.north && other.south <= north && west <= other.east && other.west <= east
}
