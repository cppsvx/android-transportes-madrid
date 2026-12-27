package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.DataAttribution

/** [onOpen] receives the position of a journey. */
internal fun LazyListScope.journeys(itineraries: List<Itinerary>, onOpen: (Int) -> Unit) {
    if (itineraries.isEmpty()) {
        item { EmptyState(message = stringResource(R.string.planner_none)) }
        return
    }
    itemsIndexed(itineraries) { index, itinerary -> JourneyCard(itinerary, onClick = { onOpen(index) }) }
    item { Notes(itineraries) }
    val modes = itineraries.flatMapTo(LinkedHashSet()) { it.modes }
    if (modes.isNotEmpty()) item { DataAttribution(modes) }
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
