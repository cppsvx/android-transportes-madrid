package com.vxmad.transport.feature.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.JourneyPreference
import com.vxmad.transport.core.common.planner.JourneyQuery
import com.vxmad.transport.core.feeds.madridTimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Which end of the journey. */
enum class JourneyEnd { ORIGIN, DESTINATION }

/** Where a journey starts or ends, as the user chose it. */
@Serializable
sealed interface PlaceChoice {
    /** Where the user is. Its coordinates are never here, because Android saves this. */
    @Serializable
    data object MyLocation : PlaceChoice

    @Serializable
    data class OnMap(val latitude: Double, val longitude: Double) : PlaceChoice {
        constructor(place: GeoPoint) : this(place.latitude, place.longitude)
    }

    @Serializable
    data class AtStop(
        val mode: TransportMode,
        val stopId: String,
        val name: String,
        val latitude: Double,
        val longitude: Double,
    ) : PlaceChoice {
        constructor(stop: Stop) : this(stop.mode, stop.id, stop.name, stop.latitude, stop.longitude)
    }
}

enum class TimeChoice { LEAVE_NOW, LEAVE_AT, ARRIVE_BY }

/** What the user asks for. */
@Serializable
data class PlannerForm(
    val origin: PlaceChoice? = null,
    val destination: PlaceChoice? = null,
    val timeChoice: TimeChoice = TimeChoice.LEAVE_NOW,
    /** In Madrid. Null until the user chooses a time. */
    val dateTime: LocalDateTime? = null,
    val preference: JourneyPreference = JourneyPreference.FASTEST,
    /** Only with stops that are accessible in a wheelchair. */
    val isStepFree: Boolean = false,
) {
    val usesMyLocation: Boolean
        get() = origin == PlaceChoice.MyLocation || destination == PlaceChoice.MyLocation

    val isSamePlace: Boolean get() = origin != null && origin == destination

    val isComplete: Boolean get() = origin != null && destination != null && !isSamePlace

    fun with(end: JourneyEnd, place: PlaceChoice) = when (end) {
        JourneyEnd.ORIGIN -> copy(origin = place)
        JourneyEnd.DESTINATION -> copy(destination = place)
    }

    fun swapped() = copy(origin = destination, destination = origin)

    /** The first time, it starts at [now]. */
    fun with(choice: TimeChoice, now: Instant) = copy(
        timeChoice = choice,
        dateTime = if (choice == TimeChoice.LEAVE_NOW) dateTime else dateTime ?: now.toMinute(),
    )

    fun with(day: LocalDate) = copy(dateTime = dateTime?.let { day.atTime(it.time) })

    fun with(time: LocalTime) = copy(dateTime = dateTime?.date?.atTime(time))

    /** Null if something is missing. [myPlace] is where the user is, if it is known. */
    fun toQuery(myPlace: GeoPoint?, now: Instant): JourneyQuery? {
        val start = origin.toPoint(myPlace)
        val end = destination.toPoint(myPlace)
        if (isSamePlace || start == null || end == null) return null
        val chosenTime = dateTime?.takeIf { timeChoice != TimeChoice.LEAVE_NOW }
        return JourneyQuery(
            origin = start,
            destination = end,
            time = chosenTime?.toInstant(madridTimeZone) ?: now,
            isArrival = timeChoice == TimeChoice.ARRIVE_BY,
            preference = preference,
            isStepFree = isStepFree,
        )
    }
}

private fun Instant.toMinute(): LocalDateTime =
    toLocalDateTime(madridTimeZone).run { date.atTime(LocalTime(hour, minute)) }

private fun PlaceChoice?.toPoint(myPlace: GeoPoint?): GeoPoint? = when (this) {
    null -> null
    PlaceChoice.MyLocation -> myPlace
    is PlaceChoice.OnMap -> GeoPoint(latitude, longitude)
    is PlaceChoice.AtStop -> GeoPoint(latitude, longitude)
}
