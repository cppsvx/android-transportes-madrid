package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.DataAttribution

internal fun LazyListScope.journeys(itineraries: List<Itinerary>) {
    if (itineraries.isEmpty()) {
        item { EmptyState(message = stringResource(R.string.planner_none)) }
        return
    }
    items(itineraries) { JourneyRow(it) }
    item { Notes(itineraries) }
    val modes = itineraries.flatMapTo(LinkedHashSet()) { it.modes }
    if (modes.isNotEmpty()) item { DataAttribution(modes) }
}

@Composable
private fun JourneyRow(itinerary: Itinerary) {
    ListCell(
        title = stringResource(R.string.planner_times, itinerary.start.toClock(), itinerary.end.toClock()),
        subtitle = listOfNotNull(durationText(itinerary.start, itinerary.end), changesText(itinerary))
            .joinToString(" · "),
    )
}

/** What is only an estimate. */
@Composable
internal fun Notes(itineraries: List<Itinerary>) {
    val legs = itineraries.flatMap { it.legs }
    Column(modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)) {
        if (legs.any { it is ItineraryLeg.Ride && it.isEstimated }) Note(stringResource(R.string.planner_metro_note))
        if (legs.any { it is ItineraryLeg.Walk }) Note(stringResource(R.string.planner_walk_note))
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
