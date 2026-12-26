package com.vxmad.transport.core.common

import kotlinx.datetime.LocalDate
import kotlin.time.Instant

data class Stop(
    val mode: TransportMode,
    /** The `stop_id` of the operator. It is unique only within [mode]. */
    val id: String,
    /** The number on the sign of the stop, if it has one. */
    val code: String?,
    val name: String,
    /** Often the address. */
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    /** Null if the operator does not say. */
    val isWheelchairAccessible: Boolean?,
) {
    val ref get() = StopRef(mode, id)
    val place get() = GeoPoint(latitude, longitude)
}

/** What identifies a [Stop]. */
data class StopRef(val mode: TransportMode, val id: String)

/** A line. Some operators, such as Renfe, publish a line as several routes with the same [shortName]. */
data class Route(
    val mode: TransportMode,
    /** The `route_id` of the operator. It is unique only within [mode]. */
    val id: String,
    /** The number or code of the line, such as `C1`. */
    val shortName: String?,
    val longName: String?,
    /** As 0xRRGGBB. */
    val colour: Int?,
    val textColour: Int?,
    /** It runs only at night, according to its timetable. */
    val isNight: Boolean = false,
) {
    val ref get() = RouteRef(mode, id)
}

/** What identifies a [Route]. */
data class RouteRef(val mode: TransportMode, val id: String)

/** A departure of the timetable. It says nothing about delays: that needs real time. */
data class ScheduledDeparture(
    /** With [serviceDay], what real-time feeds use to name a trip. */
    val tripId: String,
    /** The day the trip belongs to: the day before for a trip that started before midnight. */
    val serviceDay: LocalDate,
    val route: Route,
    /** What the vehicle shows, or the name of its last stop. */
    val destination: String?,
    val directionId: Int?,
    /** The position of the stop in the trip. */
    val stopSequence: Int,
    val time: Instant,
)

/** The state of the timetables of a mode that are saved on the phone. */
data class FeedStatus(
    val mode: TransportMode,
    /** When the data was last known to be the latest. Null if there is no data yet. */
    val updatedAt: Instant?,
    val hasLastUpdateFailed: Boolean,
    /** The data can be out of date: the last update failed, it is too old, or its timetable has ended. */
    val isStale: Boolean,
    /** False if the operator publishes only its lines and stops. Then a stop without departures means nothing. */
    val hasTimetable: Boolean = true,
)

/** Something that was read from the phone, with the state of the data it comes from. */
data class Cached<out T>(val value: T, val status: FeedStatus)
