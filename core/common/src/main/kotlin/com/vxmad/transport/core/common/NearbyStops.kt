package com.vxmad.transport.core.common

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METRES = 6_371_008.8

data class NearbyStop(
    val stop: Stop,
    /** In a straight line: the way on foot is longer. */
    val distanceMetres: Double,
)

/** The [limit] stops that are nearest to [place], from near to far. */
fun List<Stop>.nearestTo(place: GeoPoint, limit: Int): List<NearbyStop> =
    map { NearbyStop(it, place.metresTo(GeoPoint(it.latitude, it.longitude))) }
        .sortedBy { it.distanceMetres }
        .take(limit)

/** In a straight line over the ground (haversine formula). */
fun GeoPoint.metresTo(other: GeoPoint): Double {
    val latitudes = Math.toRadians(other.latitude - latitude)
    val longitudes = Math.toRadians(other.longitude - longitude)
    val parallels = cos(Math.toRadians(latitude)) * cos(Math.toRadians(other.latitude))
    val squaredHalfChord = sin(latitudes / 2).pow(2) + parallels * sin(longitudes / 2).pow(2)
    // Rounding can give a little more than 1 for the opposite side of the world.
    return 2 * EARTH_RADIUS_METRES * asin(sqrt(squaredHalfChord.coerceAtMost(1.0)))
}
