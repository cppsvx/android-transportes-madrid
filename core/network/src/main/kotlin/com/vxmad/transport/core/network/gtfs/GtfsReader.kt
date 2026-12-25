package com.vxmad.transport.core.network.gtfs

import com.vxmad.transport.core.network.gtfs.GtfsTypes.colour
import com.vxmad.transport.core.network.gtfs.GtfsTypes.date
import com.vxmad.transport.core.network.gtfs.GtfsTypes.int
import com.vxmad.transport.core.network.gtfs.GtfsTypes.latitude
import com.vxmad.transport.core.network.gtfs.GtfsTypes.longitude
import com.vxmad.transport.core.network.gtfs.GtfsTypes.text
import com.vxmad.transport.core.network.gtfs.GtfsTypes.time
import kotlinx.datetime.DayOfWeek
import java.io.InputStream
import java.util.zip.ZipFile

private const val PICKUP_NOT_AVAILABLE = 1
private const val WHEELCHAIR_ACCESSIBLE = 1
private const val WHEELCHAIR_NOT_ACCESSIBLE = 2
private const val SERVICE_ADDED = 1
private const val SERVICE_REMOVED = 2

/** Opens a table, such as `stops.txt`, or returns null if the feed does not have it. */
fun interface GtfsFiles {
    fun open(table: String): InputStream?
}

/** The tables of a GTFS zip. */
fun ZipFile.gtfsFiles() = GtfsFiles { table -> getEntry(table)?.let(::getInputStream) }

/** Receives what [GtfsReader] reads, in the order of these functions. */
interface GtfsHandler {
    fun onRoute(route: GtfsRoute) = Unit
    fun onTrip(trip: GtfsTrip) = Unit
    fun onFrequency(frequency: GtfsFrequency) = Unit
    fun onTripTimes(times: GtfsTripTimes) = Unit
    fun onCalendar(calendar: GtfsCalendar) = Unit
    fun onCalendarDate(date: GtfsCalendarDate) = Unit
    fun onStop(stop: GtfsStop) = Unit
    fun onShape(shape: GtfsShape) = Unit
}

/**
 * Reads a GTFS feed as a stream. It gives only the routes that [keepRoute] accepts, by `route_id`,
 * and what they use: their trips, stops with their stations, services and shapes. Of the rest it
 * does not keep anything in memory, except the stops while it reads their table.
 *
 * The rows that cannot be read go to [onRejected]. A feed that cannot be used at all ends in a
 * [GtfsException].
 */
class GtfsReader(
    private val files: GtfsFiles,
    private val keepRoute: (routeId: String) -> Boolean = { true },
    private val onRejected: (GtfsRowError) -> Unit = {},
) {
    private val routeIds = HashSet<String>()
    private val tripIds = HashSet<String>()
    private val serviceIds = HashSet<String>()
    private val stopIds = HashSet<String>()
    private val shapeIds = HashSet<String>()

    /** Reads the whole feed. Call it once. */
    fun read(handler: GtfsHandler) {
        readRoutes(handler)
        readTrips(handler)
        readFrequencies(handler)
        readStopTimes(handler)
        readCalendar(handler)
        readCalendarDates(handler)
        readStops(handler)
        readShapes(handler)
    }

    private fun readRoutes(handler: GtfsHandler) = files.readTable("routes.txt") {
        val id = required("route_id", text)
        val shortName = optional("route_short_name", text)
        val longName = optional("route_long_name", text)
        val type = required("route_type", int)
        val routeColour = optional("route_color", colour)
        val textColour = optional("route_text_color", colour)
        forEachRow(onRejected) {
            if (keepRoute(this[id])) {
                val route = GtfsRoute(
                    id = this[id],
                    shortName = orNull(shortName),
                    longName = orNull(longName),
                    type = this[type],
                    colour = orNull(routeColour),
                    textColour = orNull(textColour),
                )
                addId(routeIds, route.id)
                handler.onRoute(route)
            }
        }
    }

    private fun readTrips(handler: GtfsHandler) = files.readTable("trips.txt") {
        val id = required("trip_id", text)
        val routeId = required("route_id", text)
        val serviceId = required("service_id", text)
        val headsign = optional("trip_headsign", text)
        val directionId = optional("direction_id", int)
        val shapeId = optional("shape_id", text)
        forEachRow(onRejected) {
            if (keepRoute(this[routeId])) {
                val trip = GtfsTrip(
                    id = this[id],
                    routeId = this[routeId],
                    serviceId = this[serviceId],
                    headsign = orNull(headsign),
                    directionId = orNull(directionId),
                    shapeId = orNull(shapeId),
                )
                if (trip.routeId !in routeIds) reject(GtfsProblem.UnknownReference(routeId.name, trip.routeId))
                addId(tripIds, trip.id)
                serviceIds += trip.serviceId
                trip.shapeId?.let(shapeIds::add)
                handler.onTrip(trip)
            }
        }
    }

    private fun readFrequencies(handler: GtfsHandler) = files.readOptionalTable("frequencies.txt") {
        val tripId = required("trip_id", text)
        val start = required("start_time", time)
        val end = required("end_time", time)
        val headway = required("headway_secs", int)
        forEachRow(onRejected) {
            if (this[tripId] in tripIds) {
                val frequency = GtfsFrequency(this[tripId], this[start], this[end], this[headway])
                if (frequency.headwaySeconds <= 0) {
                    reject(GtfsProblem.InvalidNumber(headway.name, frequency.headwaySeconds.toString()))
                }
                handler.onFrequency(frequency)
            }
        }
    }

    private fun readStopTimes(handler: GtfsHandler) = files.readTable("stop_times.txt") {
        val tripId = required("trip_id", text)
        val stopId = required("stop_id", text)
        val sequence = required("stop_sequence", int)
        val arrivalTime = required("arrival_time", time)
        val departureTime = required("departure_time", time)
        val pickup = optional("pickup_type", int)
        val trips = RowGroups<GtfsStopTime>("stop_times.txt") { id, rows ->
            handler.onTripTimes(GtfsTripTimes(id, rows.sortedBy { it.sequence }))
        }
        forEachRow(onRejected) {
            val id = this[tripId]
            if (id in tripIds) {
                val arrival = orNull(arrivalTime)
                val departure = orNull(departureTime)
                val stopTime = GtfsStopTime(
                    stopId = this[stopId],
                    sequence = this[sequence],
                    arrival = arrival ?: departure,
                    departure = departure ?: arrival,
                    isPickupAllowed = orNull(pickup) != PICKUP_NOT_AVAILABLE,
                )
                stopIds += stopTime.stopId
                trips.add(id, stopTime)
            }
        }
        trips.finish()
    }

    private fun readCalendar(handler: GtfsHandler) = files.readOptionalTable("calendar.txt") {
        val serviceId = required("service_id", text)
        val days = DayOfWeek.entries.associateWith { required(it.name.lowercase(), int) }
        val firstDay = required("start_date", date)
        val lastDay = required("end_date", date)
        val readIds = HashSet<String>()
        forEachRow(onRejected) {
            if (this[serviceId] in serviceIds) {
                val calendar = GtfsCalendar(
                    serviceId = this[serviceId],
                    daysOfWeek = days.filterValues { this[it] == 1 }.keys,
                    firstDay = this[firstDay],
                    lastDay = this[lastDay],
                )
                addId(readIds, calendar.serviceId)
                handler.onCalendar(calendar)
            }
        }
    }

    private fun readCalendarDates(handler: GtfsHandler) = files.readOptionalTable("calendar_dates.txt") {
        val serviceId = required("service_id", text)
        val day = required("date", date)
        val exception = required("exception_type", int)
        forEachRow(onRejected) {
            if (this[serviceId] in serviceIds) {
                val type = this[exception]
                if (type != SERVICE_ADDED && type != SERVICE_REMOVED) {
                    reject(GtfsProblem.InvalidNumber(exception.name, type.toString()))
                }
                handler.onCalendarDate(GtfsCalendarDate(this[serviceId], this[day], isAdded = type == SERVICE_ADDED))
            }
        }
    }

    /** A station can come after its platforms, so this small table is read before giving any stop. */
    private fun readStops(handler: GtfsHandler) = files.readTable("stops.txt") {
        val id = required("stop_id", text)
        val code = optional("stop_code", text)
        val name = required("stop_name", text)
        val description = optional("stop_desc", text)
        val stopLatitude = required("stop_lat", latitude)
        val stopLongitude = required("stop_lon", longitude)
        val parentId = optional("parent_station", text)
        val wheelchair = optional("wheelchair_boarding", int)
        val stops = LinkedHashMap<String, GtfsStop>()
        forEachRow(onRejected) {
            val stop = GtfsStop(
                id = this[id],
                code = orNull(code),
                name = this[name],
                description = orNull(description),
                latitude = this[stopLatitude],
                longitude = this[stopLongitude],
                parentId = orNull(parentId),
                isWheelchairAccessible = when (orNull(wheelchair)) {
                    WHEELCHAIR_ACCESSIBLE -> true
                    WHEELCHAIR_NOT_ACCESSIBLE -> false
                    else -> null
                },
            )
            if (stop.id in stops) reject(GtfsProblem.DuplicateId(stop.id))
            stops[stop.id] = stop
        }
        val stationIds = stops.values.filter { it.id in stopIds }.mapNotNullTo(HashSet()) { it.parentId }
        stops.values.filter { it.id in stopIds || it.id in stationIds }.forEach(handler::onStop)
    }

    private fun readShapes(handler: GtfsHandler) = files.readOptionalTable("shapes.txt") {
        val shapeId = required("shape_id", text)
        val pointLatitude = required("shape_pt_lat", latitude)
        val pointLongitude = required("shape_pt_lon", longitude)
        val sequence = required("shape_pt_sequence", int)
        val shapes = RowGroups<Pair<Int, GtfsPoint>>("shapes.txt") { id, rows ->
            handler.onShape(GtfsShape(id, rows.sortedBy { it.first }.map { it.second }))
        }
        forEachRow(onRejected) {
            val id = this[shapeId]
            if (id in shapeIds) {
                shapes.add(id, this[sequence] to GtfsPoint(this[pointLatitude], this[pointLongitude]))
            }
        }
        shapes.finish()
    }
}

private fun GtfsFiles.readTable(name: String, read: GtfsTable.() -> Unit) {
    if (!readOptionalTable(name, read)) throw GtfsException.MissingTable(name)
}

/** Returns false if the feed does not have the table. */
private fun GtfsFiles.readOptionalTable(name: String, read: GtfsTable.() -> Unit): Boolean {
    val input = open(name) ?: return false
    input.use { GtfsTable(name, it).read() }
    return true
}

private fun GtfsTable.addId(ids: MutableSet<String>, id: String) {
    if (!ids.add(id)) reject(GtfsProblem.DuplicateId(id))
}

/** Joins consecutive rows with the same id, and passes them to [onGroup] when the id changes. */
private class RowGroups<T>(private val table: String, private val onGroup: (id: String, rows: List<T>) -> Unit) {
    private val finishedIds = HashSet<String>()
    private var id: String? = null
    private var rows = ArrayList<T>()

    fun add(rowId: String, row: T) {
        if (rowId != id) {
            finish()
            if (rowId in finishedIds) throw GtfsException.NotGrouped(table, rowId)
            id = rowId
        }
        rows += row
    }

    fun finish() {
        val finishedId = id ?: return
        finishedIds += finishedId
        onGroup(finishedId, rows)
        id = null
        rows = ArrayList()
    }
}
