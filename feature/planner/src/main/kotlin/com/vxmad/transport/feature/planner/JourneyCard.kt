package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.alerts.AlertCount
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.nearby.distanceText
import com.vxmad.transport.transit.kit.toClock

private const val MIN_WALK_METRES = 5

/** A shorter one is only the way between two platforms, and its distance would be rounded to 0 m. */
internal val ItineraryLeg.Walk.isWorthShowing: Boolean get() = metres >= MIN_WALK_METRES

/** When a journey starts and ends, how long it takes, and its legs in order. */
@Composable
internal fun JourneyCard(itinerary: Itinerary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // TalkBack reads the card at once, as any button.
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            TimesAndDuration(itinerary)
            Legs(itinerary.legs)
            Summary(itinerary)
        }
    }
}

/** They are in two lines if the text is large. */
@Composable
private fun TimesAndDuration(itinerary: Itinerary) {
    val start = itinerary.start.toClock()
    val end = itinerary.end.toClock()
    val spoken = stringResource(R.string.planner_times_spoken, start, end)
    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = stringResource(R.string.planner_times, start, end),
            modifier = Modifier.semantics { contentDescription = spoken },
            style = MaterialTheme.typography.titleLarge,
        )
        Text(text = durationText(itinerary.start, itinerary.end), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Legs(legs: List<ItineraryLeg>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        legs.forEach { leg ->
            when (leg) {
                is ItineraryLeg.Walk -> if (leg.isWorthShowing) WalkSign(leg.metres)

                is ItineraryLeg.Ride -> Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModeBadge(leg.route.mode)
                    RouteBadge(leg.route)
                    AlertCount(LocalActiveAlerts.current.about(leg))
                }
            }
        }
    }
}

@Composable
private fun WalkSign(metres: Int) {
    val distance = distanceText(metres.toDouble())
    val spoken = stringResource(R.string.planner_walk, distance)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.planner_ic_walk), contentDescription = null, Modifier.size(20.dp))
        Text(
            text = distance,
            modifier = Modifier.semantics { contentDescription = spoken },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Where and when the user has to be first, and the changes. */
@Composable
private fun Summary(itinerary: Itinerary) {
    val firstRide = itinerary.rides.firstOrNull()
    val texts = listOfNotNull(
        firstRide?.let { stringResource(R.string.planner_first_ride, it.start.toClock(), it.calls.first().stop.name) },
        listOfNotNull(
            changesText(itinerary) ?: stringResource(R.string.planner_only_walk),
            if (itinerary.rides.any { it.isEstimated }) stringResource(R.string.planner_approximate) else null,
        ).joinToString(" · "),
    )
    Column {
        texts.forEach {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun JourneyCardPreview() {
    TransporteMadridTheme {
        Surface {
            Column { previewItineraries().forEach { JourneyCard(it, onClick = {}) } }
        }
    }
}
