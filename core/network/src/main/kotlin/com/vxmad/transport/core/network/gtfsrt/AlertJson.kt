package com.vxmad.transport.core.network.gtfsrt

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertCause
import com.vxmad.transport.core.common.alerts.AlertEffect
import com.vxmad.transport.core.common.alerts.AlertPeriod
import com.vxmad.transport.core.common.alerts.AlertTarget
import com.vxmad.transport.core.common.alerts.AlertText
import com.vxmad.transport.core.common.alerts.ServiceAlert
import kotlinx.serialization.Serializable
import kotlin.time.Instant

// As in GtfsRtClient, the cause and the effect are text so that a new one does not break the feed.

@Serializable
internal class AlertJson(
    val activePeriod: List<PeriodJson> = emptyList(),
    val informedEntity: List<TargetJson> = emptyList(),
    val cause: String? = null,
    val effect: String? = null,
    val url: TranslatedJson? = null,
    val headerText: TranslatedJson? = null,
    val descriptionText: TranslatedJson? = null,
) {
    /** Null if it says nothing. */
    fun toAlert(mode: TransportMode, id: String): ServiceAlert? {
        val title = headerText?.toText()
        val description = descriptionText?.toText()
        if (title == null && description == null) return null
        return ServiceAlert(
            mode = mode,
            id = id,
            // Only the codes "unknown" and "other" have the ending.
            cause = AlertCause.entries.find { cause == it.name || cause == "${it.name}_CAUSE" } ?: AlertCause.UNKNOWN,
            effect = AlertEffect.entries.find { effect == it.name || effect == "${it.name}_EFFECT" }
                ?: AlertEffect.UNKNOWN,
            periods = activePeriod.map { it.toPeriod() },
            targets = informedEntity.mapNotNull { it.toTarget() },
            title = title,
            description = description,
            url = url?.toText(),
        )
    }
}

@Serializable
internal class PeriodJson(val start: Long? = null, val end: Long? = null) {
    // As with the times of the trips, some producers write 0 when there is none.
    fun toPeriod() = AlertPeriod(start?.toInstant(), end?.toInstant())

    private fun Long.toInstant() = takeIf { it > 0 }?.let(Instant::fromEpochSeconds)
}

@Serializable
internal class TargetJson(
    val agencyId: String? = null,
    val routeId: String? = null,
    val stopId: String? = null,
    val trip: AlertTripJson? = null,
) {
    /**
     * Null if it is only about one trip, which must not look like a problem of its whole line, or if it is
     * about something that the app does not know.
     */
    fun toTarget(): AlertTarget? {
        val isWholeNetwork = agencyId != null && routeId == null && stopId == null
        return when {
            trip?.tripId != null -> null
            routeId != null || stopId != null || trip?.routeId != null -> AlertTarget(routeId ?: trip?.routeId, stopId)
            isWholeNetwork -> AlertTarget()
            else -> null
        }
    }
}

@Serializable
internal class AlertTripJson(val tripId: String? = null, val routeId: String? = null)

@Serializable
internal class TranslatedJson(val translation: List<TranslationJson> = emptyList()) {
    fun toText(): AlertText? {
        val texts = translation.mapNotNull { it.toEntry() }
            // Renfe says that its Valencian texts are also in Spanish. The first one is the Spanish one.
            .distinctBy { (language, _) -> language }
        return if (texts.isEmpty()) null else AlertText(texts.toMap())
    }
}

@Serializable
internal class TranslationJson(val text: String = "", val language: String? = null) {
    fun toEntry(): Pair<String?, String>? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        // `es-ES` is `es` too.
        return language?.substringBefore('-')?.lowercase()?.ifEmpty { null } to lines.joinToString("\n")
    }
}
