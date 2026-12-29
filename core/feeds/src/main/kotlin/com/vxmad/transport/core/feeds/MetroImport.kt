package com.vxmad.transport.core.feeds

import com.vxmad.transport.core.common.PolylineEncoder
import com.vxmad.transport.core.network.crtm.MetroItinerary
import com.vxmad.transport.core.network.crtm.MetroNetwork
import com.vxmad.transport.core.network.crtm.MetroStation
import com.vxmad.transport.core.network.gtfs.GtfsStopTime

/** It is the same word in Spanish and in English. */
private const val CIRCULAR = "Circular"

/**
 * Writes the lines and stations of Metro as the snapshot [snapshotId].
 *
 * They have no times. Each itinerary is saved as one trip without times, whose service never runs:
 * the lines have their stops and paths, and no departure is made up.
 *
 * Throws an [UnusableFeedException], before writing anything, if the network is not complete.
 */
fun writeMetroNetwork(network: MetroNetwork, snapshotId: Long, rows: SnapshotRows) {
    if (network.itineraries.isEmpty()) throw UnusableFeedException("No lines")
    val stations = MergedStations(network)
    MetroWriter(SnapshotKeys(snapshotId), rows, stations).write(network.itineraries)
}

/** People see one station where CRTM has one for each line. */
private class MergedStations(network: MetroNetwork) {
    private val stationOf: Map<String, MetroStation> = network.stations
        // Some stations with another name are in the same complex, because a corridor joins them.
        .groupBy { it.complexId to it.name }
        .values
        .flatMap { parts ->
            // Always the same one, because the favourites and the fares have its identifier: that of Metro, if any.
            val main = parts.minWith(compareBy({ it.isLightMetro }, { it.id.length }, { it.id }))
            val access = parts.map { it.isWheelchairAccessible }.distinct().singleOrNull()
            parts.map { it.id to main.copy(isWheelchairAccessible = access) }
        }
        .toMap()

    operator fun get(partId: String): MetroStation =
        stationOf[partId] ?: throw UnusableFeedException("The station $partId is missing")

    /** Those of some line. */
    val used: List<MetroStation> = network.itineraries.flatMap { it.stationIds }.map { get(it) }.distinct()
}

private class MetroWriter(
    private val keys: SnapshotKeys,
    private val rows: SnapshotRows,
    private val stations: MergedStations,
) {
    private val stopKeys = KeyMap(keys.counter())
    private val shapeKeys = keys.counter()
    private val tripKeys = keys.counter()
    private val patterns = PatternWriter(keys, stopKeys, rows)

    fun write(itineraries: List<MetroItinerary>) {
        val service = ServiceEntity(keys.counter().next(), daysOfWeek = 0, firstDay = 0, lastDay = 0)
        rows.insertServices(listOf(service))
        rows.insertStops(stations.used.map(::stopOf))
        val routeKeys = keys.counter()
        // 1, 2… 12, then R, and then the light metro: ML1, ML2 and ML3.
        val lineOrder = compareBy<String>({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it.length }, { it })
        itineraries.groupBy { it.line }.toSortedMap(lineOrder).forEach { (line, ofLine) ->
            val route = RouteEntity(routeKeys.next(), line, line, nameOf(ofLine), colour = null, textColour = null)
            rows.insertRoutes(listOf(route))
            rows.insertTrips(ofLine.map { tripOf(it, route.key, service.key) })
        }
        patterns.finish()
    }

    private fun stopOf(station: MetroStation) = StopEntity(
        key = stopKeys[station.id],
        stopId = station.id,
        code = null,
        name = station.name,
        description = station.address,
        latitude = station.location.latitude,
        longitude = station.location.longitude,
        parentKey = null,
        isWheelchairAccessible = station.isWheelchairAccessible,
    )

    private fun tripOf(itinerary: MetroItinerary, routeKey: Long, serviceKey: Long): TripEntity {
        val stops = itinerary.stationIds.mapIndexed { index, id ->
            GtfsStopTime(stations[id].id, index, arrival = null, departure = null, isPickupAllowed = true)
        }
        return TripEntity(
            key = tripKeys.next(),
            tripId = itinerary.id.toString(),
            routeKey = routeKey,
            serviceKey = serviceKey,
            patternKey = patterns.findOrAdd(stops, start = 0),
            lastStopKey = stopKeys[stops.last().stopId],
            shapeKey = shapeOf(itinerary),
            headsign = null,
            directionId = itinerary.direction,
            startTime = 0,
        )
    }

    private fun shapeOf(itinerary: MetroItinerary): Long? = itinerary.path?.let { path ->
        val encoder = PolylineEncoder()
        path.forEach { encoder.add(it.latitude, it.longitude) }
        shapeKeys.next().also { rows.insertShapes(listOf(ShapeEntity(it, encoder.encoded()))) }
    }

    /** The two ends, also if passengers change trains in the middle. Null if they are not clear. */
    private fun nameOf(itineraries: List<MetroItinerary>): String? {
        val parts = itineraries.filter { it.direction == 0 }.map { part -> part.stationIds.map { stations[it] } }
        if (parts.any { it.first() == it.last() }) return CIRCULAR
        val start = parts.map { it.first() }.singleOrNull { start -> parts.none { it.last() == start } }
        val end = parts.map { it.last() }.singleOrNull { end -> parts.none { it.first() == end } }
        return if (start == null || end == null) null else "${start.name} - ${end.name}"
    }
}
