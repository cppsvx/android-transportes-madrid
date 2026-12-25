package com.vxmad.transport.core.data.feed

import com.vxmad.transport.core.common.PolylineEncoder
import com.vxmad.transport.core.data.cache.KeyMap
import com.vxmad.transport.core.data.cache.RouteEntity
import com.vxmad.transport.core.data.cache.ShapeEntity
import com.vxmad.transport.core.data.cache.SnapshotDao
import com.vxmad.transport.core.data.cache.SnapshotKeys
import com.vxmad.transport.core.data.cache.StopEntity
import com.vxmad.transport.core.data.cache.TripEntity
import com.vxmad.transport.core.network.gtfs.GtfsCalendar
import com.vxmad.transport.core.network.gtfs.GtfsCalendarDate
import com.vxmad.transport.core.network.gtfs.GtfsFrequency
import com.vxmad.transport.core.network.gtfs.GtfsHandler
import com.vxmad.transport.core.network.gtfs.GtfsRoute
import com.vxmad.transport.core.network.gtfs.GtfsShape
import com.vxmad.transport.core.network.gtfs.GtfsStop
import com.vxmad.transport.core.network.gtfs.GtfsTrip
import com.vxmad.transport.core.network.gtfs.GtfsTripTimes
import kotlinx.datetime.LocalDate

/**
 * Turns a GTFS feed into the rows of one snapshot, and writes them in batches. Call [finish] at the end.
 *
 * It keeps in memory the trips until their times arrive, and the different patterns.
 */
internal class SnapshotWriter(keys: SnapshotKeys, dao: SnapshotDao, private val expandsFrequencies: Boolean) :
    GtfsHandler {
    private val routeKeys = KeyMap(keys.counter())
    private val stopKeys = KeyMap(keys.counter())
    private val shapeKeys = KeyMap(keys.counter())
    private val tripKeys = keys.counter()

    private val routes = Batch(dao::insertRoutes)
    private val stops = Batch(dao::insertStops)
    private val trips = Batch(dao::insertTrips)
    private val shapes = Batch(dao::insertShapes)
    private val patterns = PatternWriter(keys, stopKeys, dao)
    private val calendar = CalendarWriter(keys, dao)

    private val pendingTrips = HashMap<String, GtfsTrip>()
    private val frequencies = HashMap<String, MutableList<GtfsFrequency>>()

    /** The number of rows that the feed gave, without those of the shapes. */
    var rowCount = 0
        private set

    var hasTrips = false
        private set

    val firstDay: LocalDate? get() = calendar.firstDay
    val lastDay: LocalDate? get() = calendar.lastDay

    override fun onRoute(route: GtfsRoute) {
        rowCount++
        routes.add(
            RouteEntity(
                key = routeKeys[route.id],
                routeId = route.id,
                shortName = route.shortName,
                longName = route.longName,
                colour = route.colour,
                textColour = route.textColour,
            ),
        )
    }

    override fun onTrip(trip: GtfsTrip) {
        rowCount++
        pendingTrips[trip.id] = trip
    }

    override fun onFrequency(frequency: GtfsFrequency) {
        rowCount++
        if (expandsFrequencies) frequencies.getOrPut(frequency.tripId, ::mutableListOf) += frequency
    }

    /** A trip without any time never leaves, so it is not saved. */
    override fun onTripTimes(times: GtfsTripTimes) {
        rowCount += times.stopTimes.size
        val trip = pendingTrips.remove(times.tripId) ?: return
        val start = times.stopTimes.firstNotNullOfOrNull { it.departure }?.seconds ?: return
        val patternKey = patterns.findOrAdd(times.stopTimes, start)
        val startTimes = frequencies.remove(trip.id)?.flatMap { it.startTimes() } ?: listOf(start)
        startTimes.forEach { startTime ->
            trips.add(
                TripEntity(
                    key = tripKeys.next(),
                    tripId = trip.id,
                    routeKey = routeKeys[trip.routeId],
                    serviceKey = calendar.keyOf(trip.serviceId),
                    patternKey = patternKey,
                    lastStopKey = stopKeys[times.stopTimes.last().stopId],
                    shapeKey = trip.shapeId?.let(shapeKeys::get),
                    headsign = trip.headsign,
                    directionId = trip.directionId,
                    startTime = startTime,
                ),
            )
        }
        hasTrips = true
    }

    override fun onCalendar(calendar: GtfsCalendar) {
        rowCount++
        this.calendar.add(calendar)
    }

    override fun onCalendarDate(date: GtfsCalendarDate) {
        rowCount++
        calendar.add(date)
    }

    override fun onStop(stop: GtfsStop) {
        rowCount++
        stops.add(
            StopEntity(
                key = stopKeys[stop.id],
                stopId = stop.id,
                code = stop.code,
                name = stop.name,
                description = stop.description,
                latitude = stop.latitude,
                longitude = stop.longitude,
                parentKey = stop.parentId?.let(stopKeys::get),
                isWheelchairAccessible = stop.isWheelchairAccessible,
            ),
        )
    }

    override fun onShape(shape: GtfsShape) {
        val encoder = PolylineEncoder()
        shape.points.forEach { encoder.add(it.latitude, it.longitude) }
        shapes.add(ShapeEntity(shapeKeys[shape.id], encoder.encoded()))
    }

    /** Writes what is left. */
    fun finish() {
        listOf(routes, stops, trips, shapes).forEach { it.flush() }
        patterns.finish()
        calendar.finish()
    }
}

private fun GtfsFrequency.startTimes() = start.seconds until end.seconds step headwaySeconds
