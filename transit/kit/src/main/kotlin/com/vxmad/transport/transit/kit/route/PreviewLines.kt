package com.vxmad.transport.transit.kit.route

import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.lines.DayTimetable
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.common.lines.LineDeparture
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

// For previews and tests.

internal val previewMonday = LocalDate(2026, 12, 28)
private val saturday = LocalDate(2026, 12, 26)
private val sunday = LocalDate(2026, 12, 27)

internal fun previewLine(
    name: String = "C9",
    stops: List<String> = listOf("Cercedilla", "Puerto de Navacerrada", "Los Cotos"),
    mode: TransportMode = TransportMode.CERCANIAS,
    colour: Int? = 0xF18E00,
): LineUi = LineUi(
    route = previewRoute(name, colour, mode),
    directions = listOf(
        previewDirection(0, listOf(stops), mode),
        previewDirection(1, listOf(stops.reversed()), mode),
    ),
)

internal fun previewBranchedLine() = LineUi(
    route = previewRoute("632", null, TransportMode.INTERURBAN_BUS)
        .copy(longName = "MADRID (Moncloa)-GALAPAGAR-COLMENAREJO"),
    directions = listOf(
        previewDirection(
            id = 0,
            branches = listOf(
                listOf("MONCLOA", "LA NAVATA", "URB.EL GUIJO", "COLONIA ESPAÑA"),
                listOf("PºMORET", "LA NAVATA", "URB.EL GUIJO"),
            ),
            mode = TransportMode.INTERURBAN_BUS,
        ),
    ),
)

internal fun previewDirection(id: Int, branches: List<List<String>>, mode: TransportMode): DirectionUi {
    val stops = branches.map { names -> names.map { previewStop(mode, it) } }
    return DirectionUi(
        id = id,
        branches = branchesOf(stops),
        mainStop = stops.first().first(),
        hours = mapOf(
            DayType.WEEKDAY to previewTimetable(previewMonday, 6.hours, 24.hours + 30.minutes, 15.minutes),
            DayType.SATURDAY to previewTimetable(saturday, 9.hours, 9.hours, 1.hours),
            DayType.SUNDAY to DayTimetable(sunday, emptyList()),
        ),
        boardableStopIds = stops.flatMap { it.dropLast(1) }.map { it.id }.toSet(),
    )
}

internal fun previewTimetable(day: LocalDate, first: Duration, last: Duration, every: Duration) = DayTimetable(
    day = day,
    departures = generateSequence(first) { it + every }
        .takeWhile { it <= last }
        .map { LineDeparture(it, lastStopId = "END") }
        .toList(),
)

internal fun previewFound(line: LineUi, isStale: Boolean = false) = RouteUiState.Found(
    line = line,
    timetable = FeedStatus(
        mode = line.route.mode,
        updatedAt = previewNow,
        hasLastUpdateFailed = isStale,
        isStale = isStale,
        hasTimetable = line.route.mode != TransportMode.METRO,
    ),
    timetableRefresh = RefreshState.IDLE,
)
