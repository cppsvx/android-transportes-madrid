package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo
import kotlin.math.roundToInt

/** What a train loses at each station: it brakes, waits and speeds up. */
private const val SECONDS_PER_STATION = 35

/** Between stations, 45 km/h. */
private const val METRES_PER_SECOND = 12.5

/** The tunnels are longer than a straight line. */
private const val TUNNEL_DETOUR = 1.1

/**
 * The pattern of a line of Metro. Nobody publishes its times, so these are an estimate from the
 * distances (docs/DECISIONS.md, D17). Never show them as those of a timetable.
 *
 * In a circular line, which ends where it starts, the trains go on. So it has two laps, for those who
 * pass through that station.
 */
fun estimatedPattern(stops: IntArray, places: List<GeoPoint>): StopPattern {
    val isCircular = stops.size > 2 && stops.first() == stops.last()
    val calls = if (isCircular) stops + stops.drop(1) else stops
    val times = IntArray(calls.size)
    for (index in 1 until calls.size) {
        val metres = places[calls[index - 1]].metresTo(places[calls[index]]) * TUNNEL_DETOUR
        times[index] = times[index - 1] + SECONDS_PER_STATION + (metres / METRES_PER_SECOND).roundToInt()
    }
    return StopPattern(
        stops = calls,
        arrivals = times,
        departures = times,
        canBoard = BooleanArray(calls.size) { it < calls.lastIndex },
        canAlight = BooleanArray(calls.size) { it > 0 },
    )
}
