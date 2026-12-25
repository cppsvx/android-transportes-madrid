package com.vxmad.transport.core.network.gtfs

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

// One class per row of a GTFS table, except GtfsTripTimes and GtfsShape, which join the rows of a
// trip or of a shape. A null means that the feed leaves the value blank.

data class GtfsRoute(
    val id: String,
    val shortName: String?,
    val longName: String?,
    /** `route_type`: 1 is metro, 2 is rail and 3 is bus. */
    val type: Int,
    /** As 0xRRGGBB. */
    val colour: Int?,
    val textColour: Int?,
)

data class GtfsTrip(
    val id: String,
    val routeId: String,
    val serviceId: String,
    val headsign: String?,
    /** 0 or 1. Its meaning is different in each feed, and Renfe does not give it. */
    val directionId: Int?,
    val shapeId: String?,
)

data class GtfsStopTime(
    val stopId: String,
    val sequence: Int,
    /** Null at stops where the feed gives no exact time. */
    val arrival: GtfsTime?,
    val departure: GtfsTime?,
    val isPickupAllowed: Boolean,
)

/** Every stop of a trip, by `stop_sequence`. */
data class GtfsTripTimes(val tripId: String, val stopTimes: List<GtfsStopTime>)

/** The trip leaves every [headwaySeconds] from [start] until [end], which is not included. */
data class GtfsFrequency(val tripId: String, val start: GtfsTime, val end: GtfsTime, val headwaySeconds: Int)

data class GtfsStop(
    val id: String,
    /** The number on the sign of the stop. */
    val code: String?,
    val name: String,
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    /** The station that this platform belongs to. */
    val parentId: String?,
    val isWheelchairAccessible: Boolean?,
)

/** The days of the week when a service runs, both dates included. */
data class GtfsCalendar(
    val serviceId: String,
    val daysOfWeek: Set<DayOfWeek>,
    val firstDay: LocalDate,
    val lastDay: LocalDate,
)

/** An exception to [GtfsCalendar]: that day the service runs ([isAdded]) or does not run. */
data class GtfsCalendarDate(val serviceId: String, val date: LocalDate, val isAdded: Boolean)

data class GtfsPoint(val latitude: Double, val longitude: Double)

/** The path of some trips, by `shape_pt_sequence`. */
data class GtfsShape(val id: String, val points: List<GtfsPoint>)
