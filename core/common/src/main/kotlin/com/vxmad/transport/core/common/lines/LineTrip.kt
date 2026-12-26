package com.vxmad.transport.core.common.lines

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** One run of a line, on the days of a service. */
class LineTrip(
    val pattern: TripPattern,
    val days: ServiceDays,
    /** 0 or 1. Null if the operator does not say. */
    val directionId: Int?,
    /** In seconds from the start of the service day. */
    val startTime: Int,
    /** Identifies the path that it follows on the map. Null if the operator does not say. */
    val pathKey: Long? = null,
)

/** The stops of a trip, in order. Many trips share one. */
class TripPattern(val calls: List<TripCall>) {
    val stopIds: List<String> = calls.map { it.stopId }
}

class TripCall(
    val stopId: String,
    /** In seconds from the start of the trip. Null if the operator does not say. */
    val departureOffset: Int?,
    /** False at the last stop, and where the vehicle only lets people off. */
    val isBoardable: Boolean,
)

/** The days when a trip runs. */
class ServiceDays(
    private val daysOfWeek: Set<DayOfWeek>,
    private val firstDay: LocalDate,
    private val lastDay: LocalDate,
    /** The days when it runs or not, whatever the week says. */
    private val exceptions: Map<LocalDate, Boolean> = emptyMap(),
) {
    fun runsOn(day: LocalDate): Boolean =
        exceptions[day] ?: (day in firstDay..lastDay && day.dayOfWeek in daysOfWeek)
}
