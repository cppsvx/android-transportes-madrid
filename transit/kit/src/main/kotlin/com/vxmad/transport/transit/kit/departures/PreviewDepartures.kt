package com.vxmad.transport.transit.kit.departures

import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.departures.toBoard
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.transit.kit.previewRoute
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// For previews and tests.

/** 12:37 in Madrid. */
internal val previewNow = Instant.parse("2026-12-24T11:37:00Z")

/** [minutes] are from [previewNow] to the time of the timetable. */
internal fun previewDeparture(
    line: String,
    destination: String,
    minutes: Int,
    delay: Int? = null,
    isCancelled: Boolean = false,
    colour: Int? = 0x75B6E0,
    direction: Int? = null,
) = LiveDeparture(
    tripId = "$line-$destination-$minutes",
    serviceDay = previewNow.toLocalDateTime(madridTimeZone).date,
    route = previewRoute(line, colour),
    destination = destination,
    directionId = direction,
    stopSequence = 1,
    scheduled = previewNow + minutes.minutes,
    predicted = delay?.let { previewNow + (minutes + it).minutes },
    isCancelled = isCancelled,
)

private val sampleDepartures = listOf(
    previewDeparture("C1", "Aeropuerto T4", minutes = 3, delay = 3),
    previewDeparture("C1", "Aeropuerto T4", minutes = 33),
    previewDeparture("C5", "Móstoles-El Soto", minutes = 0, delay = 0, colour = 0xFECB00),
    previewDeparture("C5", "Móstoles-El Soto", minutes = 8, isCancelled = true, colour = 0xFECB00),
    previewDeparture("C5", "Móstoles-El Soto", minutes = 16, colour = 0xFECB00),
    previewDeparture("C3", "Aranjuez", minutes = 75, colour = 0x952585),
    previewDeparture("C8", "Cercedilla", minutes = 20, isCancelled = true, colour = 0x808080),
)

/** Those of a stop of Metro, which has no timetable. */
internal fun previewWithoutTimetable(): DeparturesUiState {
    val state = previewDepartures(RealTimeState.UNSUPPORTED, departures = emptyList())
    return state.copy(timetable = state.timetable.copy(mode = TransportMode.METRO, hasTimetable = false))
}

internal fun previewDepartures(
    realTime: RealTimeState = RealTimeState.LIVE,
    departures: List<LiveDeparture> = sampleDepartures,
    isTimetableStale: Boolean = false,
): DeparturesUiState {
    val updatedAt = previewNow.takeIf { realTime == RealTimeState.LIVE }
    return DeparturesUiState(
        board = LiveDepartures(departures, realTime, updatedAt).toBoard(previewNow, maxPerLine = 3),
        now = previewNow,
        realTimeUpdatedAt = updatedAt,
        timetable = FeedStatus(
            mode = TransportMode.CERCANIAS,
            updatedAt = previewNow - 7.hours,
            hasLastUpdateFailed = isTimetableStale,
            isStale = isTimetableStale,
        ),
        isRefreshing = false,
    )
}
