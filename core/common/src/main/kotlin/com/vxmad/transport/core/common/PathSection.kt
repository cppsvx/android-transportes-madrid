package com.vxmad.transport.core.common

import kotlin.math.cos

/** Two sides of a street are nearer than this, and two stops are further. */
private const val SAME_PLACE_METRES = 100.0

/**
 * The section of a path from [start] to [end], which are places next to it, such as two stops. If the path
 * passes several times, it is the section whose ends are the nearest to them, in the direction of the path.
 *
 * Renfe publishes some paths from the end of the trip to its start. The section goes against the path only if
 * the other direction does not pass next to both places.
 */
fun List<GeoPoint>.sectionBetween(start: GeoPoint, end: GeoPoint): List<GeoPoint> {
    val along = nearestSection(start, end)
    val against = asReversed().nearestSection(start, end)
    return when {
        along == null || against == null -> this
        along.metres <= against.metres + SAME_PLACE_METRES -> cut(along)
        else -> asReversed().cut(against)
    }
}

private fun List<GeoPoint>.cut(section: Pair<PlaceOnPath, PlaceOnPath>): List<GeoPoint> {
    val (first, last) = section
    return listOf(first.place) + subList(first.segment + 1, last.segment + 1) + last.place
}

/** Where it starts and where it ends. Null if the path has no segments. */
private fun List<GeoPoint>.nearestSection(start: GeoPoint, end: GeoPoint): Pair<PlaceOnPath, PlaceOnPath>? {
    var bestStart: PlaceOnPath? = null
    var best: Pair<PlaceOnPath, PlaceOnPath>? = null
    for (segment in 0 until lastIndex) {
        val startHere = nearestOnSegment(segment, start)
        val endHere = nearestOnSegment(segment, end)
        val starts = listOfNotNull(bestStart, startHere.takeIf { it.part <= endHere.part })
        val pair = starts.minByOrNull { it.metres }?.let { it to endHere }
        if (pair != null && (best == null || pair.metres < best.metres)) best = pair
        if (bestStart == null || startHere.metres < bestStart.metres) bestStart = startHere
    }
    return best
}

/** A place of a path: a [part] of the way, from 0 to 1, between the points [segment] and [segment] + 1. */
private class PlaceOnPath(val segment: Int, val part: Double, val place: GeoPoint, val metres: Double)

private val Pair<PlaceOnPath, PlaceOnPath>.metres get() = first.metres + second.metres

private fun List<GeoPoint>.nearestOnSegment(segment: Int, place: GeoPoint): PlaceOnPath {
    val from = this[segment]
    val to = this[segment + 1]
    // A degree of longitude is shorter than one of latitude. A city is small enough to be flat.
    val scale = cos(Math.toRadians(place.latitude))
    val x = (to.longitude - from.longitude) * scale
    val y = to.latitude - from.latitude
    val squaredLength = x * x + y * y
    val part = if (squaredLength == 0.0) {
        0.0
    } else {
        val along = (place.longitude - from.longitude) * scale * x + (place.latitude - from.latitude) * y
        (along / squaredLength).coerceIn(0.0, 1.0)
    }
    val nearest = GeoPoint(
        latitude = from.latitude + part * y,
        longitude = from.longitude + part * (to.longitude - from.longitude),
    )
    return PlaceOnPath(segment, part, nearest, nearest.metresTo(place))
}
