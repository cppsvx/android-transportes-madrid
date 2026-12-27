package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.GeoPoint
import kotlin.time.Instant

/** Finds journeys. The screens know only this, so what is behind it can change. */
fun interface JourneyPlanner {
    /** It can take some seconds, and it stops if it is cancelled. */
    suspend fun plan(query: JourneyQuery): JourneyAnswer
}

data class JourneyQuery(
    val origin: GeoPoint,
    val destination: GeoPoint,
    /** When to leave or, with [isArrival], when to be there. */
    val time: Instant,
    val isArrival: Boolean = false,
    val preference: JourneyPreference = JourneyPreference.FASTEST,
    /**
     * Only with stops that their operator says that are accessible in a wheelchair. Unlike [preference], the
     * answer always respects it, even if then there is no journey.
     */
    val isStepFree: Boolean = false,
)

/** What matters most to the user. If nothing fits it, the answer has the other journeys. */
enum class JourneyPreference {
    FASTEST,
    FEWER_CHANGES,
    LESS_WALKING,
}

sealed interface JourneyAnswer {
    /** No timetable was downloaded yet. */
    data object NoTimetables : JourneyAnswer

    /** The best one first. Empty if there is no way to go. */
    data class Found(val itineraries: List<Itinerary>) : JourneyAnswer
}
