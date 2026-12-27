package com.vxmad.transport.transit.kit.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.alerts.MatchedAlert
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.data.AlertRepository
import com.vxmad.transport.core.designsystem.component.AlertBadge
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.koin.compose.koinInject

/** The alerts of every mode that are active now. */
@Immutable
class ActiveAlerts(private val alerts: List<MatchedAlert>) {
    /** Those of a line, also if they are only about some of its stops. */
    fun about(route: RouteRef): List<MatchedAlert> = alerts.filter { it.isAbout(route) }

    /** Those of a stop, such as a lift, and not those of its lines. */
    fun about(stop: StopRef): List<MatchedAlert> = alerts.filter { it.isAbout(stop) }

    /** Those of what a line does at a stop. */
    fun about(route: RouteRef, stop: StopRef): List<MatchedAlert> = alerts.filter { it.isAbout(route, stop) }

    /** Those that matter to who makes this ride, if they will not have ended by then. */
    fun about(ride: ItineraryLeg.Ride): List<MatchedAlert> {
        val stopIds = ride.calls.map { it.stop.id }
        return alerts.filter { it.isAboutRide(ride.route.ref, stopIds) && it.alert.isActiveAt(ride.start) }
    }
}

/**
 * The lines and the stops are in many screens, and all of them mark those with alerts, so the alerts do
 * not go through the parameters. Empty until [ProvideActiveAlerts], as in the previews.
 */
val LocalActiveAlerts = compositionLocalOf { ActiveAlerts(emptyList()) }

/** Gives the alerts to [content], and keeps them up to date while it is visible. */
@Composable
fun ProvideActiveAlerts(repository: AlertRepository = koinInject(), content: @Composable () -> Unit) {
    val modes by repository.alerts.collectAsStateWithLifecycle(emptyList())
    val alerts = remember(modes) { ActiveAlerts(modes.flatMap { it.alerts }) }
    CompositionLocalProvider(LocalActiveAlerts provides alerts, content = content)
}

/** How many there are. Without any, nothing. */
@Composable
fun AlertCount(alerts: List<MatchedAlert>, modifier: Modifier = Modifier) {
    if (alerts.isNotEmpty()) AlertBadge(alerts.size, modifier)
}

/** [AlertCount] for the end of a row, or null without alerts, so that it leaves no gap. */
internal fun alertCountOrNull(alerts: List<MatchedAlert>): (@Composable () -> Unit)? =
    if (alerts.isEmpty()) null else ({ AlertCount(alerts) })

/** What the operator says, for the screen of the line, the stop or the journey that it is about. */
@Composable
fun AlertNotices(alerts: List<MatchedAlert>, modifier: Modifier = Modifier) {
    if (alerts.isEmpty()) return
    Column(
        modifier = modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        alerts.forEach { WarningBanner(message = alertText(it.alert)) }
    }
}

@ThemePreviews
@Composable
private fun AlertNoticesPreview() {
    TransporteMadridTheme {
        Surface { AlertNotices(previewAlerts()) }
    }
}
