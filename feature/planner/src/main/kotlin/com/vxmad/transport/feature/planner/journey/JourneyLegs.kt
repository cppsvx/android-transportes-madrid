package com.vxmad.transport.feature.planner.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.LegProblem
import com.vxmad.transport.core.common.planner.LiveLeg
import com.vxmad.transport.core.common.planner.StopCall
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.feature.planner.R
import com.vxmad.transport.feature.planner.durationText
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.alerts.AlertNotices
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.departures.LiveIcon
import com.vxmad.transport.transit.kit.nearby.distanceText
import com.vxmad.transport.transit.kit.R as KitR

/** A walk to a stop or to the destination. */
@Composable
internal fun WalkRow(walk: ItineraryLeg.Walk, modifier: Modifier = Modifier) {
    val target = walk.to?.let { stringResource(R.string.planner_walk_to, it.name) }
        ?: stringResource(R.string.planner_walk_to_destination)
    ListCell(
        title = stringResource(R.string.planner_walk, distanceText(walk.metres.toDouble())),
        modifier = modifier,
        subtitle = "$target · ${durationText(walk.start, walk.end)}",
        leading = { Icon(painterResource(R.drawable.planner_ic_walk), contentDescription = null) },
    )
}

/** A line, from where the user gets on to where they get off. The stops between them are hidden at first. */
@Composable
internal fun RideRows(
    leg: LiveLeg,
    onOpenStop: (StopRef) -> Unit,
    onShowOnMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val planned = leg.planned as ItineraryLeg.Ride
    val expected = leg.expected as ItineraryLeg.Ride
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val calls = planned.calls.zip(expected.calls)
    val between = calls.drop(1).dropLast(1)
    Column(modifier = modifier) {
        HorizontalDivider()
        RideHeader(leg, planned, expected)
        AlertNotices(LocalActiveAlerts.current.about(planned))
        CallRow(calls.first(), onOpenStop, isBoarding = true)
        if (between.isNotEmpty()) {
            TextButton(onClick = { isOpen = !isOpen }, modifier = Modifier.padding(horizontal = Spacing.small)) {
                Text(
                    if (isOpen) {
                        stringResource(R.string.planner_hide_stops)
                    } else {
                        pluralStringResource(R.plurals.planner_show_stops, between.size, between.size)
                    },
                )
            }
        }
        if (isOpen) between.forEach { CallRow(it, onOpenStop) }
        CallRow(calls.last(), onOpenStop)
        TextButton(onClick = onShowOnMap, modifier = Modifier.padding(horizontal = Spacing.small)) {
            Text(stringResource(R.string.planner_show_on_map))
        }
        HorizontalDivider()
    }
}

@Composable
private fun RideHeader(leg: LiveLeg, planned: ItineraryLeg.Ride, expected: ItineraryLeg.Ride) {
    Column(modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ModeBadge(planned.route.mode)
            RouteBadge(planned.route)
            planned.destination?.let {
                Text(stringResource(KitR.string.kit_direction_to, it), style = MaterialTheme.typography.titleMedium)
            }
            if (leg.isLive && leg.problem != LegProblem.CANCELLED) {
                DelayBadge(planned.end, expected.end)
                LiveIcon(stringResource(KitR.string.kit_live))
            }
        }
        if (planned.isEstimated) {
            Text(
                text = stringResource(R.string.planner_approximate),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        leg.problem?.let {
            Text(
                text = stringResource(it.textRes),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

internal val LegProblem.textRes: Int
    get() = when (this) {
        LegProblem.CANCELLED -> R.string.planner_cancelled
        LegProblem.MISSED -> R.string.planner_missed
    }

/** [call] is the planned one and the expected one. */
@Composable
private fun CallRow(call: Pair<StopCall, StopCall>, onOpenStop: (StopRef) -> Unit, isBoarding: Boolean = false) {
    val planned = call.first
    val expected = call.second
    ListCell(
        title = planned.stop.name,
        leading = {
            if (isBoarding) {
                ExpectedTime(planned.departure, expected.departure)
            } else {
                ExpectedTime(planned.arrival, expected.arrival)
            }
        },
        onClick = { onOpenStop(planned.stop.ref) },
    )
}
