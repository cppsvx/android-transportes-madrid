// The examples are easier to read with their numbers.
@file:Suppress("MagicNumber")

package com.vxmad.transport.feature.planner

import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.StopCall
import com.vxmad.transport.core.common.planner.TripRef
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** 10:00 in Madrid. */
internal val previewTime = Instant.parse("2026-12-28T09:00:00Z")

/** For previews and tests. */
internal fun previewForm() = PlannerForm(
    origin = PlaceChoice.MyLocation,
    destination = PlaceChoice.AtStop(TransportMode.CERCANIAS, "1", "Madrid-Aeropuerto T4", 40.49, -3.59),
    timeChoice = TimeChoice.ARRIVE_BY,
    dateTime = LocalDateTime(2026, 12, 28, 10, 0),
)

/** For previews and tests: from Sol to Barajas, by train and then by Metro, and by train only. */
internal fun previewItineraries(): List<Itinerary> {
    val sol = previewStop(TransportMode.CERCANIAS, "Sol")
    val ministerios = previewStop(TransportMode.CERCANIAS, "Nuevos Ministerios")
    val chamartin = previewStop(TransportMode.CERCANIAS, "Chamartín")
    val airport = previewStop(TransportMode.CERCANIAS, "Aeropuerto T4")
    val metroMinisterios = previewStop(TransportMode.METRO, "Nuevos Ministerios")
    val metroAirport = previewStop(TransportMode.METRO, "Aeropuerto T-4")
    return listOf(
        Itinerary(
            listOf(
                previewWalk(null, sol, metres = 102, start = 6, end = 8),
                previewRide("C3", listOf(sol to 8, ministerios to 13)),
                previewWalk(ministerios, metroMinisterios, metres = 40, start = 13, end = 14),
                previewRide("8", listOf(metroMinisterios to 19, metroAirport to 44)),
                previewWalk(metroAirport, null, metres = 26, start = 44, end = 45),
            ),
        ),
        Itinerary(listOf(previewRide("C1", listOf(sol to 60, chamartin to 72, airport to 125)))),
    )
}

/** With each stop, the minute when the vehicle is there. Metro has no timetable. */
internal fun previewRide(line: String, calls: List<Pair<Stop, Int>>): ItineraryLeg.Ride {
    val mode = calls.first().first.mode
    val isMetro = mode == TransportMode.METRO
    return ItineraryLeg.Ride(
        route = previewRoute(line, colour = null, mode),
        destination = calls.last().first.name,
        directionId = null,
        calls = calls.mapIndexed { index, (stop, minute) ->
            val time = previewTime + minute.minutes
            StopCall(stop, arrival = time, departure = time, sequence = if (isMetro) null else index + 1)
        },
        trip = if (isMetro) null else TripRef("trip $line", LocalDate(2026, 12, 28)),
    )
}

/** [start] and [end] are minutes. */
internal fun previewWalk(from: Stop?, to: Stop?, metres: Int, start: Int, end: Int) =
    ItineraryLeg.Walk(from, to, metres, previewTime + start.minutes, previewTime + end.minutes)
