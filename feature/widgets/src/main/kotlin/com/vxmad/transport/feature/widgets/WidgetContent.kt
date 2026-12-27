package com.vxmad.transport.feature.widgets

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.departures.LineDepartures
import com.vxmad.transport.core.common.departures.toBoard
import com.vxmad.transport.transit.kit.displayName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Enough for the time between two refreshes, also if Android delays one because the phone is asleep. */
private const val SAVED_TIMES_PER_LINE = 12

/** Where the departures of a widget come from, or why there are none. */
internal enum class WidgetSource {
    /** There is no stop to show yet. */
    NO_STOP,

    /** The timetables have not been downloaded yet. */
    NOT_DOWNLOADED,

    /** The timetable no longer has the stop. */
    STOP_NOT_FOUND,

    /** The operator publishes no timetable. */
    UNPUBLISHED,

    /** There is no real time, and the timetable can be out of date. */
    STALE_TIMETABLE,
    TIMETABLE,
    REAL_TIME,
}

/** What a widget shows. It is saved on the phone, so drawing the widget needs neither the network nor the database. */
@Serializable
internal data class WidgetContent(
    /** Null with [WidgetSource.NO_STOP]. */
    val stopId: String?,
    /** Null if it is not known. */
    val stopName: String?,
    val source: WidgetSource,
    /** When [lines] were read or, with real time, when the operator made its predictions. */
    val updatedAt: Instant,
    /** With [WidgetSource.UNPUBLISHED], they are the lines of the stop, without times. */
    val lines: List<WidgetLine> = emptyList(),
) {
    /** The lines that still have something to leave at [now], the first one to leave first. */
    fun linesFrom(now: Instant): List<WidgetLine> = lines
        .map { line -> line.copy(times = line.times.filter { it.time >= now }) }
        .filter { it.times.isNotEmpty() }
        .sortedBy { it.times.first().time }
}

/** A line to one destination. */
@Serializable
internal data class WidgetLine(
    /** Null if real time added the trip and does not say its line. */
    val name: String?,
    /** As in [Route.colour]. */
    val colour: Int? = null,
    val isNight: Boolean = false,
    val destination: String? = null,
    val times: List<WidgetTime> = emptyList(),
) {
    constructor(route: Route) : this(route.displayName, route.colour, route.isNight)
}

@Serializable
internal data class WidgetTime(val time: Instant, val isCancelled: Boolean = false)

/** The operator can answer without a word about this stop. Its times are only those of the timetable then. */
internal fun LiveDepartures.widgetSource(isStale: Boolean): WidgetSource = when {
    realTime == RealTimeState.LIVE && departures.any { it.predicted != null || it.isCancelled } ->
        WidgetSource.REAL_TIME

    isStale -> WidgetSource.STALE_TIMETABLE

    else -> WidgetSource.TIMETABLE
}

/** What leaves from [now] in the direction that the user chose at the stop, or in any if it is null. */
internal fun LiveDepartures.toWidgetLines(now: Instant, directionId: Int?): List<WidgetLine> =
    toBoard(now, SAVED_TIMES_PER_LINE).lines(directionId).map { it.toWidgetLine() }

private fun LineDepartures.toWidgetLine(): WidgetLine {
    val line = route?.let(::WidgetLine) ?: WidgetLine(name = null)
    return line.copy(destination = destination, times = departures.map { it.toWidgetTime() })
}

private fun LiveDeparture.toWidgetTime() = WidgetTime(time, isCancelled)
