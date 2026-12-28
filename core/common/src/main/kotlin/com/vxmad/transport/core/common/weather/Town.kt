package com.vxmad.transport.core.common.weather

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo
import kotlinx.datetime.TimeZone

/** Farther from every town, the user is not in Spain. */
private const val MAX_DISTANCE_METRES = 50_000

/** A municipality of Spain. [centre] is that of its main town, and never the place of the user. */
data class Town(val name: String, val centre: GeoPoint, val timeZone: TimeZone)

/** The town of who does not say where they are, or is not in Spain. It is the same as in the list of [Towns]. */
val madrid = Town("Madrid", GeoPoint(40.417, -3.703), TimeZone.of("Europe/Madrid"))

/** The [districts] of a city: its border can be nearer to the centre of the next town than to its own. */
data class TownPlaces(val town: Town, val districts: List<GeoPoint> = emptyList())

class Towns(val all: List<TownPlaces>) {
    /** Null if they are all too far. */
    fun nearestTo(place: GeoPoint): Town? = all
        .map { it.town to it.distanceTo(place) }
        .minByOrNull { (_, distance) -> distance }
        ?.takeIf { (_, distance) -> distance <= MAX_DISTANCE_METRES }
        ?.first

    private fun TownPlaces.distanceTo(place: GeoPoint) =
        districts.fold(town.centre.metresTo(place)) { nearest, district -> minOf(nearest, district.metresTo(place)) }
}
