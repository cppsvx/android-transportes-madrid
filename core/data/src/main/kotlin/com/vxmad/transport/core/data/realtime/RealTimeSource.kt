package com.vxmad.transport.core.data.realtime

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import java.io.IOException
import kotlin.time.Instant

/** Where the real time of a mode comes from. A mode without one has only its timetable. */
interface RealTimeSource {
    val mode: TransportMode

    /**
     * It knows each trip by its id, so one question can have all the stops of a trip, whatever the stop is.
     * The others only compare the vehicles that they expect at a stop with its whole timetable.
     */
    val knowsTrips: Boolean get() = false

    /**
     * Returns the [scheduled] departures of a stop with what is known about each one, and the
     * departures that are not in the timetable. The order does not matter.
     *
     * Throws an [IOException] if there is no real time now. The answer can be old: who asks for it
     * looks at its age.
     */
    suspend fun liveDepartures(stopId: String, scheduled: List<ScheduledDeparture>): RealTimeAnswer
}

/** [updatedAt] is when the operator made the predictions, not when the phone read them. */
class RealTimeAnswer(val departures: List<LiveDeparture>, val updatedAt: Instant)
