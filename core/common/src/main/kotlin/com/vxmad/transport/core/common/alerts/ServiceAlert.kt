package com.vxmad.transport.core.common.alerts

import com.vxmad.transport.core.common.TransportMode
import kotlin.time.Instant

/** The operators write in it, and it is what the app shows if there is no text in the language of the user. */
private const val DEFAULT_LANGUAGE = "es"

/** Something unusual in the service, as its operator says it. */
data class ServiceAlert(
    val mode: TransportMode,
    /** It is unique only within [mode]. */
    val id: String,
    val cause: AlertCause,
    val effect: AlertEffect,
    /** When it is shown. Without any, always. */
    val periods: List<AlertPeriod>,
    /** What it is about. It is about something if any of them is. */
    val targets: List<AlertTarget>,
    /** Null if the operator gives none, as Renfe. */
    val title: AlertText?,
    val description: AlertText?,
    /** A page with more details. */
    val url: AlertText?,
) {
    fun isActiveAt(time: Instant): Boolean = periods.isEmpty() || periods.any { time in it }
}

// The names are those of GTFS-RT, without "CAUSE" or "EFFECT".

enum class AlertCause {
    UNKNOWN,
    OTHER,
    TECHNICAL_PROBLEM,
    STRIKE,
    DEMONSTRATION,
    ACCIDENT,
    HOLIDAY,
    WEATHER,
    MAINTENANCE,
    CONSTRUCTION,
    POLICE_ACTIVITY,
    MEDICAL_EMERGENCY,
}

enum class AlertEffect {
    UNKNOWN,
    OTHER,
    NO_SERVICE,
    REDUCED_SERVICE,
    SIGNIFICANT_DELAYS,
    DETOUR,
    ADDITIONAL_SERVICE,
    MODIFIED_SERVICE,
    STOP_MOVED,
    NO_EFFECT,
    ACCESSIBILITY_ISSUE,
}

/** From [start], or always before [end] without it, until just before [end], or for ever without it. */
data class AlertPeriod(val start: Instant?, val end: Instant?) {
    operator fun contains(time: Instant): Boolean = (start == null || time >= start) && (end == null || time < end)
}

/**
 * What an alert is about: a route, a stop, or with both, that route only at that stop. With none of
 * them, it is the whole network.
 */
data class AlertTarget(val routeId: String? = null, val stopId: String? = null)

/** The same text in several languages, by their code, such as `es`. The code is null if it is not known. */
data class AlertText(val byLanguage: Map<String?, String>) {
    constructor(text: String) : this(mapOf(null to text))

    init {
        require(byLanguage.isNotEmpty()) { "A text without words" }
    }

    /** In [language] or, if there is none, in the one that most people will understand. */
    fun inLanguage(language: String): String =
        byLanguage[language] ?: byLanguage[null] ?: byLanguage[DEFAULT_LANGUAGE] ?: byLanguage.values.first()
}
