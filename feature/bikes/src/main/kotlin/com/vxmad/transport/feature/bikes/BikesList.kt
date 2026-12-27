package com.vxmad.transport.feature.bikes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.location.ListOrigin
import com.vxmad.transport.transit.kit.location.NearestFirst
import kotlin.time.Instant

/** The stations of [state], with the nearest ones first if it is known where the user is. */
@Composable
internal fun BikesList(state: BikesUiState, user: ListOrigin, actions: BikesActions) {
    val stations = remember(state.stations, user.place) { state.stations.nearestTo(user.place) }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { state.systems.mapNotNull { it.updatedAt }.minOrNull()?.let { UpdatedAt(it) } }
        item {
            NearestFirst(
                askText = stringResource(R.string.bikes_nearest_first),
                origin = user,
                onAsk = actions.onUseLocation,
                onSolve = actions.onSolve,
            )
        }
        // Without keys: with them, the list would scroll after a station that changes its place.
        items(stations) {
            BikeStationRow(
                nearby = it,
                onClick = { actions.onOpenStation(it.station.ref) },
                showSystem = state.systems.size > 1,
            )
        }
        item { BikesAttribution(state.systems.map { it.system }) }
    }
}

@Composable
private fun UpdatedAt(time: Instant) {
    Text(
        text = stringResource(R.string.bikes_updated, formatDateAndTime(time)),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}
