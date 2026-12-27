package com.vxmad.transport.transit.kit.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertCause
import com.vxmad.transport.core.common.alerts.AlertEffect
import com.vxmad.transport.core.common.alerts.AlertPeriod
import com.vxmad.transport.core.common.alerts.AlertTarget
import com.vxmad.transport.core.common.alerts.AlertText
import com.vxmad.transport.core.common.alerts.MatchedAlert
import com.vxmad.transport.core.common.alerts.ServiceAlert
import com.vxmad.transport.core.common.alerts.matchedWith
import com.vxmad.transport.core.common.alerts.startedAt
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.eachLineOnce
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stop.LineLink
import kotlin.time.Instant

/** An alert, and what it is about. Each line and each stop opens its screen. [now] is when it is active. */
@Composable
internal fun AlertItem(
    match: MatchedAlert,
    now: Instant,
    onOpenLine: (RouteRef) -> Unit,
    onOpenStop: (StopRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        if (match.isAboutEverything) {
            AlertLine(stringResource(R.string.kit_alert_whole_network))
        }
        if (match.routes.isNotEmpty()) LineLinks(match.routes, onOpenLine)
        match.stops.forEach { stop ->
            ListCell(
                title = stop.name,
                trailing = { Icon(painterResource(R.drawable.kit_ic_chevron_right), contentDescription = null) },
                onClick = { onOpenStop(stop.ref) },
            )
        }
        AlertTexts(match.alert)
        match.alert.startedAt(now)?.let { start ->
            Text(
                text = stringResource(R.string.kit_alert_since, formatDateAndTime(start)),
                modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        HorizontalDivider(Modifier.padding(top = Spacing.small))
    }
}

/** What the operator says, in the language of the phone if it can be. */
@Composable
internal fun alertText(alert: ServiceAlert): String {
    val language = LocalConfiguration.current.locales[0].language
    return listOfNotNull(alert.title, alert.description).joinToString("\n") { it.inLanguage(language) }
}

@Composable
private fun AlertTexts(alert: ServiceAlert) {
    val language = LocalConfiguration.current.locales[0].language
    alert.title?.let { AlertLine(it.inLanguage(language)) }
    alert.description?.let { text ->
        Text(
            text = text.inLanguage(language),
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    alert.url?.let { AlertLink(it.inLanguage(language)) }
}

@Composable
private fun AlertLine(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun LineLinks(routes: List<Route>, onOpenLine: (RouteRef) -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        routes.eachLineOnce().forEach { line -> LineLink(line, onClick = { onOpenLine(line.ref) }) }
    }
}

@Composable
private fun AlertLink(url: String) {
    val text = stringResource(R.string.kit_alert_details)
    val styles = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    Text(
        text = buildAnnotatedString { withLink(LinkAnnotation.Url(url, styles)) { append(text) } },
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** For previews and tests. */
fun previewAlert(text: String, lines: List<String> = emptyList(), stops: List<Stop> = emptyList()) =
    ServiceAlert(
        mode = TransportMode.CERCANIAS,
        id = text,
        cause = AlertCause.UNKNOWN,
        effect = AlertEffect.UNKNOWN,
        periods = listOf(AlertPeriod(previewNow, end = null)),
        targets = lines.map { AlertTarget(routeId = it) } + stops.map { AlertTarget(stopId = it.id) },
        title = null,
        description = AlertText(text),
        url = null,
    )

/** An alert of two lines and that of a lift. For previews and tests. */
internal fun previewAlerts(): List<MatchedAlert> {
    val routes = listOf("C5" to 0xFECB00, "C9" to 0xE95A0C).map { (name, colour) -> previewRoute(name, colour) }
    val stops = listOf(previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías"))
    return listOf(
        previewAlert("Los trenes circulan con demoras por una incidencia.", lines = listOf("C5", "C9")),
        previewAlert("Ascensor fuera de servicio.", stops = stops),
    ).matchedWith(routes, stops, previewNow)
}

@ThemePreviews
@Composable
private fun AlertItemPreview() {
    TransporteMadridTheme {
        Surface {
            Column { previewAlerts().forEach { AlertItem(it, previewNow, {}, {}) } }
        }
    }
}
