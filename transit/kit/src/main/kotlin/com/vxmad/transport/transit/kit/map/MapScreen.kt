package com.vxmad.transport.transit.kit.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.StopsMap
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.accent
import com.vxmad.transport.transit.kit.nameRes
import org.koin.androidx.compose.koinViewModel

/** The mode that is on the map until the user chooses another one. */
private val firstMode = TransportMode.CERCANIAS

private val stopRefSaver: Saver<StopRef?, Any> = listSaver(
    save = { stop -> stop?.let { listOf(it.mode.name, it.id) }.orEmpty() },
    restore = { (mode, id) -> StopRef(TransportMode.valueOf(mode), id) },
)

/**
 * The stops of a mode on a map. A tap on one shows its next departures.
 *
 * With [focus], the map opens over that stop, and [onBack] returns to the screen that asked for it.
 */
@Composable
fun MapScreen(
    onOpenRoute: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
    focus: StopRef? = null,
    onBack: (() -> Unit)? = null,
    viewModel: MapViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(focus?.mode ?: firstMode) }
    var openStop by rememberSaveable(stateSaver = stopRefSaver) { mutableStateOf(null) }
    LaunchedEffect(mode) { viewModel.show(mode) }

    MapContent(
        state = state,
        mode = mode,
        onSelectMode = { mode = it },
        onDownload = viewModel::downloadStops,
        modifier = modifier,
        onBack = onBack,
    ) { stops ->
        StopsMap(
            stops = stops,
            markers = TransportMode.entries.associateWith { it.accent },
            onStopClick = { openStop = it },
            modifier = Modifier.fillMaxSize(),
            focus = stops.find { it.ref == focus },
        )
    }
    openStop?.let { stop -> StopSheet(stop, onDismiss = { openStop = null }, onOpenRoute = onOpenRoute) }
}

/** [map] draws the stops. It is a parameter because the real one cannot run in previews and tests. */
@Composable
internal fun MapContent(
    state: MapUiState,
    mode: TransportMode,
    onSelectMode: (TransportMode) -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    map: @Composable (List<Stop>) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) ScreenHeader(title = stringResource(R.string.kit_map), onBack = onBack)
        ChipRow(
            labels = TransportMode.entries.map { stringResource(it.nameRes) },
            selectedIndex = mode.ordinal,
            onChipClick = { onSelectMode(TransportMode.entries[it]) },
        )
        if (state is MapUiState.Found) {
            Box(modifier = Modifier.weight(1f)) { map(state.stops) }
            DataAttribution(listOf(mode))
        } else {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                NoMap(state, onDownload)
            }
        }
    }
}

/** Why there is no map. */
@Composable
private fun NoMap(state: MapUiState, onDownload: () -> Unit) {
    when (state) {
        MapUiState.Loading -> LoadingState()

        is MapUiState.Unavailable ->
            EmptyState(message = stringResource(R.string.kit_map_unavailable, stringResource(state.mode.nameRes)))

        is MapUiState.NoStops -> NoStops(state.isDownloading, onDownload)

        is MapUiState.Found -> Unit
    }
}

@ThemePreviews
@Composable
private fun UnavailableMapPreview() = MapPreview(MapUiState.Unavailable(TransportMode.METRO))

@ThemePreviews
@Composable
private fun NoStopsMapPreview() = MapPreview(MapUiState.NoStops(isDownloading = false))

@Composable
private fun MapPreview(state: MapUiState) {
    TransporteMadridTheme {
        Surface {
            MapContent(state, TransportMode.METRO, onSelectMode = {}, onDownload = {}, onBack = {}) {}
        }
    }
}
