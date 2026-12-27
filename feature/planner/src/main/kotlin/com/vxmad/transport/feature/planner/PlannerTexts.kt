package com.vxmad.transport.feature.planner

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.departures.clockTime
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.JourneyPreference
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.transit.kit.formatDay
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val MINUTES_IN_HOUR = 60

@Composable
internal fun placeName(place: PlaceChoice): String = when (place) {
    PlaceChoice.MyLocation -> stringResource(R.string.planner_my_location)
    is PlaceChoice.OnMap -> stringResource(R.string.planner_map_place)
    is PlaceChoice.AtStop -> place.name
}

@get:StringRes
internal val TimeChoice.labelRes: Int
    get() = when (this) {
        TimeChoice.LEAVE_NOW -> R.string.planner_leave_now
        TimeChoice.LEAVE_AT -> R.string.planner_leave_at
        TimeChoice.ARRIVE_BY -> R.string.planner_arrive_by
    }

@get:StringRes
internal val JourneyPreference.labelRes: Int
    get() = when (this) {
        JourneyPreference.FASTEST -> R.string.planner_fastest
        JourneyPreference.FEWER_CHANGES -> R.string.planner_fewer_changes
        JourneyPreference.LESS_WALKING -> R.string.planner_less_walking
    }

/** Such as "Leave: Monday, December 28, 10:00". */
@Composable
internal fun timeText(form: PlannerForm): String {
    val dateTime = form.dateTime
    if (form.timeChoice == TimeChoice.LEAVE_NOW || dateTime == null) return stringResource(R.string.planner_leave_now)
    val isArrival = form.timeChoice == TimeChoice.ARRIVE_BY
    return stringResource(
        if (isArrival) R.string.planner_arrive_by_time else R.string.planner_leave_at_time,
        formatDay(dateTime.date),
        dateTime.time.toString(),
    )
}

/** On the clocks of Madrid, such as "10:04". */
internal fun Instant.toClock(): String = clockTime(this, madridTimeZone).toString()

/** Such as "35 min" or "1 h 5 min". It is the time between the two clocks, which do not show the seconds. */
@Composable
internal fun durationText(start: Instant, end: Instant): String {
    val minutes = (end.wholeMinutes - start.wholeMinutes).toInt()
    return if (minutes < MINUTES_IN_HOUR) {
        stringResource(R.string.planner_minutes, minutes)
    } else {
        stringResource(R.string.planner_hours_minutes, minutes / MINUTES_IN_HOUR, minutes % MINUTES_IN_HOUR)
    }
}

/** The minute that the clock shows, from any moment. */
internal val Instant.wholeMinutes: Long get() = epochSeconds.floorDiv(1.minutes.inWholeSeconds)

/** Null if it is all on foot. */
@Composable
internal fun changesText(itinerary: Itinerary): String? = when {
    itinerary.rides.isEmpty() -> null
    itinerary.changes == 0 -> stringResource(R.string.planner_direct)
    else -> pluralStringResource(R.plurals.planner_changes, itinerary.changes, itinerary.changes)
}
