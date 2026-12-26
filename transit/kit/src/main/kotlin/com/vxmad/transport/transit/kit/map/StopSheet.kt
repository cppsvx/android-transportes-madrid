package com.vxmad.transport.transit.kit.map

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.FavouriteButton
import com.vxmad.transport.transit.kit.departures.DeparturesUiState
import com.vxmad.transport.transit.kit.departures.previewDepartures
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stop.StopActions
import com.vxmad.transport.transit.kit.stop.StopUiState
import com.vxmad.transport.transit.kit.stop.StopViewModel
import com.vxmad.transport.transit.kit.stop.stopItems
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** What leaves from a stop of the map, over it. It has the same as the screen of the stop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StopSheet(stop: StopRef, onDismiss: () -> Unit, onOpenRoute: (RouteRef) -> Unit) {
    // The screen of the map owns it, so each stop needs a key.
    val viewModel: StopViewModel = koinViewModel(key = "${stop.mode}/${stop.id}") { parametersOf(stop) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val departures by viewModel.departures.collectAsStateWithLifecycle()
    // The colour of the screens, which is also that of the cells inside.
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        StopSheetContent(
            mode = stop.mode,
            state = state,
            departures = departures,
            actions = StopActions(
                onBack = onDismiss,
                onOpenRoute = onOpenRoute,
                onToggleFavourite = viewModel::toggleFavourite,
                onRefresh = viewModel::refreshDepartures,
                onUpdateTimetable = viewModel::updateTimetable,
                onSelectDirection = viewModel::selectDirection,
            ),
        )
    }
}

@Composable
internal fun StopSheetContent(
    mode: TransportMode,
    state: StopUiState,
    departures: DeparturesUiState?,
    actions: StopActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        item { SheetHeader(mode, state as? StopUiState.Found, actions.onToggleFavourite) }
        stopItems(mode, state, departures, actions)
    }
}

@Composable
private fun SheetHeader(mode: TransportMode, found: StopUiState.Found?, onToggleFavourite: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = Spacing.medium, end = Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = found?.stop?.name ?: stringResource(mode.nameRes),
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        if (found != null) FavouriteButton(found.stop.name, found.isFavourite, onToggleFavourite)
    }
}

@ThemePreviews
@Composable
private fun StopSheetPreview() {
    val stop = previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías")
    TransporteMadridTheme {
        Surface {
            StopSheetContent(
                mode = stop.mode,
                state = StopUiState.Found(stop, isFavourite = false, RefreshState.IDLE),
                departures = previewDepartures(),
                actions = StopActions({}, {}, {}, {}, {}, {}),
            )
        }
    }
}
