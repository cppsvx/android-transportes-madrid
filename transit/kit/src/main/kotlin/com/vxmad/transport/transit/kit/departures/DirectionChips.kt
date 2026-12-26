package com.vxmad.transport.transit.kit.departures

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.departures.DirectionDepartures
import com.vxmad.transport.core.designsystem.component.ChipFlow
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R

/** With more, the chip is too long. */
private const val MAX_DESTINATIONS = 2

/**
 * Chooses a direction, or all of them, which is null. "All" goes first and is the default, so that
 * nobody misses a bus because it was in the other direction.
 */
@Composable
internal fun DirectionChips(
    directions: List<DirectionDepartures>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ids = listOf(null) + directions.map { it.directionId }
    ChipFlow(
        labels = listOf(stringResource(R.string.kit_directions_all)) + directions.map { directionName(it) },
        // The direction that was remembered can have nothing now.
        selectedIndex = ids.indexOf(selected).coerceAtLeast(0),
        onChipClick = { onSelect(ids[it]) },
        modifier = modifier,
    )
}

/** The feed gives only a number, whose meaning depends on the line, so the destinations are its name. */
@Composable
private fun directionName(direction: DirectionDepartures): String {
    // In alphabetical order the name does not change each time that a bus leaves.
    val destinations = direction.destinations.sorted()
    val shown = destinations.take(MAX_DESTINATIONS).joinToString(", ")
    val others = destinations.size - MAX_DESTINATIONS
    return when {
        destinations.isEmpty() -> stringResource(R.string.kit_departure_unknown_destination)
        others > 0 -> stringResource(R.string.kit_direction_to_more, shown, others)
        else -> stringResource(R.string.kit_direction_to, shown)
    }
}

@ThemePreviews
@Composable
private fun DirectionChipsPreview() {
    val departures = listOf(
        previewDeparture("27", "Embajadores", minutes = 3, direction = 0),
        previewDeparture("27", "Plaza de Castilla", minutes = 5, direction = 1),
        previewDeparture("14", "Avenida Pío XII", minutes = 6, direction = 1),
        previewDeparture("150", "Virgen del Cortijo", minutes = 8, direction = 1),
    )
    val directions = previewDepartures(RealTimeState.UNSUPPORTED, departures).board.directions
    TransporteMadridTheme {
        Surface { DirectionChips(directions, selected = 0, onSelect = {}) }
    }
}
