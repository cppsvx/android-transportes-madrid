package com.vxmad.transport.feature.widgets

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.data.LiveDepartureRepository
import com.vxmad.transport.core.data.RouteRepository
import com.vxmad.transport.core.data.StopDirections
import com.vxmad.transport.core.data.StopRepository
import com.vxmad.transport.transit.kit.departures.departuresPeriod
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

/** Reads what a widget shows, with the network if the mode has real time. */
internal class WidgetContentLoader(
    private val stops: StopRepository,
    private val routes: RouteRepository,
    private val departures: LiveDepartureRepository,
    private val directions: StopDirections,
    private val clock: Clock,
) {
    /** [ref] is null if the widget has no stop yet. */
    suspend fun load(ref: StopRef?): WidgetContent {
        if (ref == null) return WidgetContent(stopId = null, stopName = null, WidgetSource.NO_STOP, clock.now())
        val stop = stops.stop(ref.mode, ref.id).first()
        val name = stop.value?.name
        return when {
            name == null -> withoutStop(ref, stop)
            stop.status.hasTimetable -> withDepartures(ref, name)
            else -> withoutTimetable(ref, name)
        }
    }

    private suspend fun withoutTimetable(ref: StopRef, name: String): WidgetContent {
        val lines = routes.routesAt(ref).first().map(::WidgetLine).distinctBy { it.name }
        return WidgetContent(ref.id, name, WidgetSource.UNPUBLISHED, clock.now(), lines)
    }

    private suspend fun withDepartures(ref: StopRef, name: String): WidgetContent {
        val found = departures.departures(ref.mode, ref.id, departuresPeriod)
            .first { it.value.realTime != RealTimeState.LOADING }
        val now = clock.now()
        val source = found.value.widgetSource(isStale = found.status.isStale)
        return WidgetContent(
            stopId = ref.id,
            stopName = name,
            source = source,
            updatedAt = found.value.updatedAt.takeIf { source == WidgetSource.REAL_TIME } ?: now,
            lines = found.value.toWidgetLines(now, directions.direction(ref).first()),
        )
    }

    private fun withoutStop(ref: StopRef, stop: Cached<Stop?>): WidgetContent {
        val isDownloaded = stop.status.updatedAt != null
        val source = if (isDownloaded) WidgetSource.STOP_NOT_FOUND else WidgetSource.NOT_DOWNLOADED
        return WidgetContent(ref.id, stopName = null, source, clock.now())
    }
}
