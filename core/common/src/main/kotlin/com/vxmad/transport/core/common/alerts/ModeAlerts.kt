package com.vxmad.transport.core.common.alerts

import com.vxmad.transport.core.common.TransportMode
import kotlin.time.Instant

/** The alerts of a mode that are active now. */
data class ModeAlerts(
    val mode: TransportMode,
    val state: AlertsState,
    /** In the order of [matchedWith]. Empty unless [state] is [AlertsState.LOADED]. */
    val alerts: List<MatchedAlert> = emptyList(),
    /** When the operator said them. */
    val updatedAt: Instant? = null,
)

enum class AlertsState {
    LOADING,
    LOADED,

    /** The timetable was not downloaded yet, so nobody knows which alerts are of Madrid. */
    NO_TIMETABLE,

    /** The operator does not answer, and what it said before is too old. */
    UNAVAILABLE,
}
