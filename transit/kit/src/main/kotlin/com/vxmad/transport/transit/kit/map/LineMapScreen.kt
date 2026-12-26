package com.vxmad.transport.transit.kit.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.LinePaths
import com.vxmad.transport.core.map.StopsMap
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.displayName
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The paths of a line and its stops on a map, in one direction. It opens in [directionId], and the user
 * can change it. A tap on a stop shows its next departures.
 */
@Composable
fun LineMapScreen(
    route: RouteRef,
    directionId: Int,
    onBack: () -> Unit,
    onOpenRoute: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LineMapViewModel = koinViewModel { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var chosenDirection by rememberSaveable { mutableIntStateOf(directionId) }
    var openStop by rememberSaveable(stateSaver = stopRefSaver) { mutableStateOf(null) }

    LineMapContent(
        mode = route.mode,
        state = state,
        directionId = chosenDirection,
        onSelectDirection = { chosenDirection = it },
        onDownload = viewModel::downloadTimetable,
        onBack = onBack,
        modifier = modifier,
    ) { direction ->
        StopsMap(
            stops = direction.stops,
            colours = mapColours(),
            onStopClick = { openStop = it },
            modifier = Modifier.fillMaxSize(),
            line = remember(direction) { LinePaths(route.mode, direction.paths) },
        )
    }
    openStop?.let { stop -> StopSheet(stop, onDismiss = { openStop = null }, onOpenRoute = onOpenRoute) }
}

/** [map] draws a direction; it is a parameter because the real one cannot run in previews and tests. */
@Composable
internal fun LineMapContent(
    mode: TransportMode,
    state: LineMapUiState,
    directionId: Int,
    onSelectDirection: (id: Int) -> Unit,
    onDownload: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    map: @Composable (DirectionOnMap) -> Unit,
) {
    val found = state as? LineMapUiState.Found
    val title = found?.let { stringResource(R.string.kit_line, it.route.displayName) } ?: stringResource(mode.nameRes)
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = title, onBack = onBack)
        if (found != null) {
            // A new timetable can have fewer directions.
            val direction = found.directions.find { it.id == directionId } ?: found.directions.first()
            if (found.directions.size > 1) {
                ChipRow(
                    labels = found.directions.map { stringResource(R.string.kit_direction_to, it.destination) },
                    selectedIndex = found.directions.indexOf(direction),
                    onChipClick = { onSelectDirection(found.directions[it].id) },
                )
            }
            if (!direction.isComplete) WarningBanner(message = stringResource(R.string.kit_map_no_path))
            Box(modifier = Modifier.weight(1f)) { map(direction) }
            DataAttribution(listOf(mode))
        } else {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                NoLine(state, onDownload)
            }
        }
    }
}

/** Why there is no map. */
@Composable
private fun NoLine(state: LineMapUiState, onDownload: () -> Unit) {
    when (state) {
        LineMapUiState.Loading -> LoadingState()
        is LineMapUiState.NoTimetable -> NoStops(state.isDownloading, onDownload)
        LineMapUiState.NotFound -> EmptyState(message = stringResource(R.string.kit_line_not_found))
        is LineMapUiState.Found -> Unit
    }
}

internal fun previewLineMap(isComplete: Boolean = true): LineMapUiState.Found {
    val stops = listOf("Embajadores", "Cibeles", "Plaza Castilla").map { previewStop(TransportMode.EMT_BUS, it) }
    fun direction(id: Int, destination: String) =
        DirectionOnMap(id, destination, stops, paths = emptyList(), isComplete = isComplete)
    return LineMapUiState.Found(
        route = previewRoute("27", null, TransportMode.EMT_BUS),
        directions = listOf(direction(0, "Plaza Castilla"), direction(1, "Embajadores")),
    )
}

@ThemePreviews
@Composable
private fun LineMapPreview() = LineMapPreview(previewLineMap(isComplete = false))

@ThemePreviews
@Composable
private fun LineNotFoundPreview() = LineMapPreview(LineMapUiState.NotFound)

@Composable
private fun LineMapPreview(state: LineMapUiState) {
    TransporteMadridTheme {
        Surface {
            LineMapContent(TransportMode.EMT_BUS, state, 0, onSelectDirection = {}, onDownload = {}, onBack = {}) {}
        }
    }
}
