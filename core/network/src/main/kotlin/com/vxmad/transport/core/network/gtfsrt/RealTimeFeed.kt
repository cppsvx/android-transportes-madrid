package com.vxmad.transport.core.network.gtfsrt

import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import kotlin.time.Instant

// What the app uses of the trip updates of GTFS-RT. A null means that the feed does not say it.

data class RealTimeFeed(
    /** When the operator created it. */
    val timestamp: Instant,
    val trips: List<TripUpdate>,
)

data class TripUpdate(
    /** The `trip_id` of the timetable, or an identifier of its own if the trip was added. */
    val tripId: String,
    val routeId: String?,
    val directionId: Int?,
    /** The service day. Renfe does not give it. */
    val startDate: LocalDate?,
    val status: TripStatus,
    /** The delay of the whole trip, for the stops that have nothing better. */
    val delay: Duration?,
    /** In the order of the trip. It can have only some stops: Renfe gives only the next one. */
    val stops: List<StopUpdate>,
)

enum class TripStatus { SCHEDULED, ADDED, CANCELLED }

/** The stop is given by [sequence], by [stopId] or by both. */
data class StopUpdate(
    val stopId: String?,
    val sequence: Int?,
    val arrival: TimeUpdate?,
    val departure: TimeUpdate?,
    val status: StopStatus,
)

enum class StopStatus { SCHEDULED, SKIPPED, NO_DATA }

/** A predicted time, as a moment, as a difference from the timetable or as both. */
data class TimeUpdate(val time: Instant?, val delay: Duration?)
