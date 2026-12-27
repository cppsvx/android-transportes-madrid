package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.decodePolyline
import com.vxmad.transport.core.common.lines.DayTimetable
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.common.lines.LineBranch
import com.vxmad.transport.core.common.lines.LineDirection
import com.vxmad.transport.core.common.lines.LineTrip
import com.vxmad.transport.core.common.lines.ServiceDays
import com.vxmad.transport.core.common.lines.TripCall
import com.vxmad.transport.core.common.lines.TripPattern
import com.vxmad.transport.core.common.lines.daysToCompare
import com.vxmad.transport.core.common.lines.lineDirections
import com.vxmad.transport.core.common.lines.typicalTimetable
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.sectionBetween
import com.vxmad.transport.core.data.cache.LineDao
import com.vxmad.transport.core.data.cache.LineRows
import com.vxmad.transport.core.feeds.bit
import com.vxmad.transport.core.feeds.madridTimeZone
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** A line from end to end, for its passengers. */
class Line(
    /** Without a long name if the operator publishes the line as several routes, because it is only that of one. */
    val route: Route,
    val directions: List<LineDirection>,
    private val stops: Map<String, Stop>,
    private val days: List<LocalDate>,
) {
    /** [id] is one of those in [directions]. */
    fun stop(id: String): Stop = stops.getValue(id)

    /** What leaves from a stop on a normal day of each type. A type is missing if the timetable has no such days. */
    fun timetables(direction: LineDirection, stopId: String): Map<DayType, DayTimetable> = buildMap {
        DayType.entries.forEach { type -> direction.typicalTimetable(stopId, type, days)?.let { put(type, it) } }
    }
}

class LineRepository(
    private val dao: LineDao,
    private val feeds: FeedStatusRepository,
    private val clock: Clock,
    /** Where the trips are put in order: a line can have thousands. */
    private val dispatcher: CoroutineDispatcher,
    private val nightLines: NightLines,
) {
    /**
     * The line of a route, changed by [transform] outside the main thread. The value is null if the
     * route is not in the timetable.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T : Any> line(ref: RouteRef, transform: suspend (Line) -> T?): Flow<Cached<T?>> {
        val lines = dao.observeSnapshotId(ref.mode)
            .distinctUntilChanged()
            .mapLatest { dao.findLine(ref.mode, ref.id)?.toLine(ref)?.let { line -> transform(line) } }
            .flowOn(dispatcher)
        return feeds.withStatus(ref.mode, lines)
    }

    /**
     * The way of a branch over the ground, from its first stop to the last one. Null if the operator
     * does not say it. Only the map needs it, so [line] does not read it.
     */
    suspend fun path(branch: LineBranch): List<GeoPoint>? =
        branch.pathKey?.let { dao.findShape(it) }?.let(::decodePolyline)

    /** The same for a ride of a journey, only between the stops where the user gets on and off. */
    suspend fun path(ride: ItineraryLeg.Ride): List<GeoPoint>? {
        val path = ride.pathKey?.let { dao.findShape(it) } ?: return null
        return withContext(dispatcher) {
            decodePolyline(path).sectionBetween(ride.calls.first().stop.place, ride.calls.last().stop.place)
        }
    }

    private suspend fun LineRows.toLine(ref: RouteRef): Line {
        val route = nightLines.toRoutes(ref.mode, routes).first { it.id == ref.id }
        return Line(
            route = if (routes.size > 1) route.copy(longName = null) else route,
            directions = lineDirections(toTrips()),
            stops = toStops(ref.mode),
            days = daysToCompare(clock.todayIn(madridTimeZone), lastDay?.let(LocalDate::fromEpochDays)),
        )
    }

    private fun LineRows.toStops(mode: TransportMode) = stops.associate { it.stopId to it.toStop(mode) }
}

private fun LineRows.toTrips(): List<LineTrip> {
    val stopIds = stops.associate { it.key to it.stopId }
    val patterns = calls.groupBy { it.patternKey }.mapValues { (_, calls) ->
        TripPattern(calls.map { TripCall(stopIds.getValue(it.stopKey), it.departureOffset, it.isBoardable) })
    }
    val days = toServiceDays()
    return trips.map { trip ->
        LineTrip(
            pattern = patterns.getValue(trip.patternKey),
            days = days.getValue(trip.serviceKey),
            directionId = trip.directionId,
            startTime = trip.startTime,
            pathKey = trip.shapeKey,
        )
    }
}

private fun LineRows.toServiceDays(): Map<Long, ServiceDays> {
    val exceptionsByService = exceptions.groupBy { it.serviceKey }
    return services.associate { service ->
        val exceptions = exceptionsByService[service.key].orEmpty()
        service.key to ServiceDays(
            daysOfWeek = DayOfWeek.entries.filter { service.daysOfWeek and it.bit != 0 }.toSet(),
            firstDay = LocalDate.fromEpochDays(service.firstDay),
            lastDay = LocalDate.fromEpochDays(service.lastDay),
            exceptions = exceptions.associate { LocalDate.fromEpochDays(it.day) to it.isAdded },
        )
    }
}
