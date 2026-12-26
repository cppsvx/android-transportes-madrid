package com.vxmad.transport.transit.kit.timetable

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.lines.DayTimetable
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.data.Line
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.route.destinationOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** What identifies the timetable of a line at a stop, in one direction. */
data class TimetableRef(val route: RouteRef, val directionId: Int, val stopId: String)

sealed interface TimetableUiState {
    data object Loading : TimetableUiState

    /** No timetable was downloaded yet. */
    data class NoTimetable(val isDownloading: Boolean) : TimetableUiState

    /** The line does not stop there: a new timetable can change it. */
    data object NotFound : TimetableUiState

    data class Found(
        val timetable: StopTimetableUi,
        val status: FeedStatus,
        val refresh: RefreshState,
        /** The one of today. A holiday is not taken into account. */
        val today: DayType,
    ) : TimetableUiState
}

data class StopTimetableUi(
    val route: Route,
    val stop: Stop,
    /** Where most of the trips of the direction go. */
    val destination: String,
    val days: Map<DayType, DayTable>,
)

/** The departures of a day, as in the timetables on paper. */
data class DayTable(
    /** A day that has this timetable. */
    val day: LocalDate,
    val hours: List<HourRow>,
    /** The letters of the trips that do not end where most of them do. Empty if all end at the same place. */
    val marks: List<DestinationMark>,
    /** Where the trips without a letter end. Null if there are no trips. */
    val usualDestination: String?,
)

/** After midnight it goes on with 0, below 23. */
data class HourRow(val hour: Int, val departures: List<MarkedDeparture>)

data class MarkedDeparture(val time: LocalTime, val mark: DestinationMark?)

data class DestinationMark(val letter: Char, val destination: String)

internal fun timetableState(
    timetable: Cached<StopTimetableUi?>,
    refresh: RefreshState,
    today: DayType,
): TimetableUiState {
    val found = timetable.value
    val status = timetable.status
    return when {
        found != null -> TimetableUiState.Found(found, status, refresh, today)
        status.updatedAt == null -> TimetableUiState.NoTimetable(isDownloading = refresh == RefreshState.RUNNING)
        else -> TimetableUiState.NotFound
    }
}

/** Null if nobody can take the line at that stop and in that direction. */
internal fun Line.timetableOf(ref: TimetableRef): StopTimetableUi? =
    directions.find { it.id == ref.directionId && ref.stopId in it.boardableStopIds }?.let { direction ->
        StopTimetableUi(
            route = route,
            stop = stop(ref.stopId),
            destination = destinationOf(direction.branches.first().stopIds.map(::stop)),
            days = timetables(direction, ref.stopId).mapValues { (_, day) -> day.toTable { stop(it).name } },
        )
    }

internal fun DayTimetable.toTable(nameOf: (stopId: String) -> String): DayTable {
    val destinations = departures.groupingBy { nameOf(it.lastStopId) }.eachCount().entries
        .sortedByDescending { it.value }
        .map { it.key }
    val marks = destinations.drop(1).mapIndexed { index, name -> DestinationMark('a' + index, name) }
    val markOf = marks.associateBy { it.destination }
    return DayTable(
        day = day,
        hours = departures.groupBy { it.time.inWholeHours }.values.map { hour ->
            HourRow(
                hour = hour.first().clockTime.hour,
                departures = hour.map { MarkedDeparture(it.clockTime, markOf[nameOf(it.lastStopId)]) },
            )
        },
        marks = marks,
        usualDestination = destinations.firstOrNull(),
    )
}
