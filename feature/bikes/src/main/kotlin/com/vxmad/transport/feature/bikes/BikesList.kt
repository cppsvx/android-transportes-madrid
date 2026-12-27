package com.vxmad.transport.feature.bikes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.formatDateAndTime
import kotlin.time.Instant

/** The stations of [state], with the nearest ones first if it is known where the user is. */
@Composable
internal fun BikesList(state: BikesUiState, user: BikesUser, actions: BikesActions) {
    val stations = remember(state.stations, user.place) { state.stations.nearestTo(user.place) }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { state.systems.mapNotNull { it.updatedAt }.minOrNull()?.let { UpdatedAt(it) } }
        item { NearestFirst(user, actions) }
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

/** The way to have the nearest stations first, if they are not. */
@Composable
private fun NearestFirst(user: BikesUser, actions: BikesActions) {
    when {
        user.place != null -> Unit

        user.problem != null -> WarningBanner(
            message = stringResource(user.problem.messageRes),
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        ) {
            BannerButton(stringResource(user.problem.solutionRes), onClick = { actions.onSolve(user.problem) })
        }

        user.canAsk -> TextButton(actions.onUseLocation, Modifier.padding(horizontal = Spacing.small)) {
            Text(stringResource(R.string.bikes_nearest_first))
        }
    }
}
