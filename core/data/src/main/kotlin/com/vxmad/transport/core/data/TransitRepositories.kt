package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.GeoArea
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.cache.DepartureRow
import com.vxmad.transport.core.data.cache.TimetableDao
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.bit
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.network.gtfs.GtfsTime
import com.vxmad.transport.core.network.gtfs.gtfsOrigin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Instant

// One repository per kind of data. They read only what is saved on the phone, so they work without
// a connection. Each value comes with the status of its feed, and a new one is sent after an update.

/** So that a mode of the city is still near in a neighbourhood without its stops. */
private const val NEAR_KILOMETRES = 20.0

class StopRepository(private val dao: TimetableDao, private val feeds: FeedStatusRepository) {
    /** Every stop of [mode], by name. Empty if nothing was downloaded yet. */
    fun stops(mode: TransportMode): Flow<Cached<List<Stop>>> =
        feeds.withStatus(mode, dao.observeStops(mode).map { stops -> stops.map { it.toStop(mode) } })

    /** The value is null if the stop is not in the timetable. */
    fun stop(mode: TransportMode, id: String): Flow<Cached<Stop?>> =
        feeds.withStatus(mode, dao.observeStop(mode, id).map { it?.toStop(mode) })

    /** The modes whose operator says which stops are accessible in a wheelchair, if any of them is. In order. */
    fun accessibleModes(): Flow<List<TransportMode>> = dao.observeAccessibleModes().map { it.sorted() }

    /**
     * The modes with stops in [area] or not far from it, in order. Those that were not downloaded yet are there too,
     * because nobody knows where their stops are.
     */
    fun modesNear(area: GeoArea): Flow<List<TransportMode>> = with(area.grownBy(NEAR_KILOMETRES)) {
        dao.observeModesOutOf(south, west, north, east).map { TransportMode.entries - it.toSet() }
    }
}

class RouteRepository(
    private val dao: TimetableDao,
    private val feeds: FeedStatusRepository,
    private val nightLines: NightLines = NightLines(dao),
) {
    /** Every route of [mode], in the order of the operator. Empty if nothing was downloaded yet. */
    fun routes(mode: TransportMode): Flow<Cached<List<Route>>> =
        feeds.withStatus(mode, dao.observeRoutes(mode).map { nightLines.toRoutes(mode, it) })

    /** What stops at [stop] on any day, in the order of the operator. */
    fun routesAt(stop: StopRef): Flow<List<Route>> =
        dao.observeRoutesAt(stop.mode, stop.id).map { nightLines.toRoutes(stop.mode, it) }

    /** The ids of the stops of each route on any day, by the id of the route. The last ones are there too. */
    fun stopsOfRoutes(mode: TransportMode): Flow<Map<String, Set<String>>> =
        dao.observeRouteStops(mode).map { rows ->
            rows.groupBy({ it.routeId }, { it.stopId }).mapValues { (_, stops) -> stops.toSet() }
        }
}

class DepartureRepository(
    private val dao: TimetableDao,
    private val feeds: FeedStatusRepository,
    private val nightLines: NightLines = NightLines(dao),
) {
    /** What leaves from a stop, according to the timetable, from [from] until [duration] later. */
    fun departures(
        mode: TransportMode,
        stopId: String,
        from: Instant,
        duration: Duration,
    ): Flow<Cached<List<ScheduledDeparture>>> {
        val until = from + duration
        // A trip that started yesterday can still be running after midnight.
        val firstDay = from.toLocalDateTime(madridTimeZone).date.minus(1, DateTimeUnit.DAY)
        val lastDay = until.toLocalDateTime(madridTimeZone).date
        val days = generateSequence(firstDay) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= lastDay }.toList()
        val departuresByDay = days.map { day ->
            dao.observeDepartures(
                mode = mode,
                stopId = stopId,
                day = day.toEpochDays(),
                dayOfWeek = day.dayOfWeek.bit,
                from = day.secondsUntil(from),
                until = day.secondsUntil(until),
            ).map { rows ->
                val nightKeys = nightLines.among(mode, rows.map { it.route })
                rows.map { it.toDeparture(it.route.toRoute(mode, isNight = it.route.key in nightKeys), day) }
            }
        }
        val departures = combine(departuresByDay) { lists -> lists.flatMap { it }.sortedBy { it.time } }
        return feeds.withStatus(mode, departures)
    }

    private fun LocalDate.secondsUntil(time: Instant) = (time - gtfsOrigin(madridTimeZone)).inWholeSeconds

    private fun DepartureRow.toDeparture(route: Route, day: LocalDate) = ScheduledDeparture(
        tripId = tripId,
        serviceDay = day,
        route = route,
        destination = destination,
        directionId = directionId,
        stopSequence = sequence,
        time = GtfsTime(time).on(day, madridTimeZone),
    )
}

internal fun StopEntity.toStop(mode: TransportMode) = Stop(
    mode = mode,
    id = stopId,
    code = code,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    isWheelchairAccessible = isWheelchairAccessible,
)

/** Only [NightLines] knows if it is a line of the night. */
internal fun RouteEntity.toRoute(mode: TransportMode, isNight: Boolean = false) = Route(
    mode = mode,
    id = routeId,
    shortName = shortName,
    longName = longName,
    colour = colour,
    textColour = textColour,
    isNight = isNight,
)
