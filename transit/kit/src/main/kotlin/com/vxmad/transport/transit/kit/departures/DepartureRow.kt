package com.vxmad.transport.transit.kit.departures

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.MatchedAlert
import com.vxmad.transport.core.common.departures.Countdown
import com.vxmad.transport.core.common.departures.LineDepartures
import com.vxmad.transport.core.common.departures.countdown
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.alerts.AlertCount
import com.vxmad.transport.transit.kit.alerts.previewAlerts
import kotlin.time.Instant

/**
 * The next departures of a line: how long until the first one that runs, and the times of all.
 * TalkBack reads the row as one element.
 *
 * [alerts] are the service alerts of the line at the stop.
 */
@Composable
internal fun DepartureRow(
    mode: TransportMode,
    line: LineDepartures,
    now: Instant,
    modifier: Modifier = Modifier,
    alerts: List<MatchedAlert> = emptyList(),
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        line.route?.let { RouteBadge(it) } ?: ModeBadge(mode)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = line.destination ?: stringResource(R.string.kit_departure_unknown_destination),
                style = MaterialTheme.typography.bodyLarge,
            )
            DepartureTimes(line.departures)
        }
        AlertCount(alerts)
        NextDeparture(line.departures.firstOrNull { !it.isCancelled }, now)
    }
}

/** [departure] is null if all of them were cancelled. */
@Composable
private fun NextDeparture(departure: LiveDeparture?, now: Instant) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (departure == null) {
            Text(
                text = stringResource(R.string.kit_departure_cancelled),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium,
            )
        } else {
            CountdownText(countdown(departure.time, now, madridTimeZone))
            if (departure.predicted != null) LiveIcon(stringResource(R.string.kit_live))
        }
    }
}

@Composable
private fun CountdownText(countdown: Countdown) {
    val text = when (countdown) {
        Countdown.Now -> stringResource(R.string.kit_departure_now)
        is Countdown.Minutes -> stringResource(R.string.kit_departure_minutes, countdown.minutes)
        is Countdown.At -> countdown.time.toString()
    }
    val spoken = spokenCountdown(countdown)
    Text(
        text = text,
        modifier = Modifier.semantics { contentDescription = spoken },
        style = MaterialTheme.typography.titleMedium,
    )
}

/** What TalkBack says instead of "3 min". */
@Composable
internal fun spokenCountdown(countdown: Countdown): String = when (countdown) {
    Countdown.Now -> stringResource(R.string.kit_departure_now)

    is Countdown.Minutes ->
        pluralStringResource(R.plurals.kit_departure_minutes_spoken, countdown.minutes, countdown.minutes)

    is Countdown.At -> countdown.time.toString()
}

/** Marks what comes from real time. Never next to a time of the timetable. */
@Composable
fun LiveIcon(contentDescription: String?) {
    Icon(
        painter = painterResource(R.drawable.kit_ic_live),
        contentDescription = contentDescription,
        modifier = Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.primary,
    )
}

@ThemePreviews
@Composable
private fun DepartureRowPreview() {
    val state = previewDepartures()
    TransporteMadridTheme {
        Surface {
            Column {
                state.board.directions.flatMap { it.lines }.forEach { line ->
                    DepartureRow(TransportMode.CERCANIAS, line, state.now, alerts = previewAlerts())
                }
            }
        }
    }
}
