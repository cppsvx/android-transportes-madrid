package com.vxmad.transport.transit.kit.lines

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.area
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.alerts.alertCountOrNull
import com.vxmad.transport.transit.kit.areaSections
import com.vxmad.transport.transit.kit.departures.TimetableStatus
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.displayName
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewRoute
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Every line of a mode. [onSearch] opens the search of its stops. With [onOpenStop], there is also a
 * list of its stations, under each of their lines.
 */
@Composable
fun LinesScreen(
    mode: TransportMode,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
    onOpenStop: ((StopRef) -> Unit)? = null,
    viewModel: LinesViewModel = koinViewModel { parametersOf(mode) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LinesContent(
        mode = mode,
        state = state,
        actions = LinesActions(onBack, onSearch, onOpenLine, onUpdate = viewModel::update),
        modifier = modifier,
        stations = onOpenStop?.let { rememberStations(viewModel, it) },
    )
}

@Composable
private fun rememberStations(viewModel: LinesViewModel, onOpenStop: (StopRef) -> Unit): StationsList {
    var isShown by rememberSaveable { mutableStateOf(false) }
    var openLines by rememberSaveable { mutableStateOf(emptyList<String>()) }
    return StationsList(
        isShown = isShown,
        groups = if (isShown) viewModel.stations.collectAsStateWithLifecycle().value else null,
        openLines = openLines,
        onShow = { isShown = it },
        onToggleLine = { line -> openLines = if (line in openLines) openLines - line else openLines + line },
        onOpenStop = onOpenStop,
    )
}

/** What the user can do in the list of lines. */
internal class LinesActions(
    val onBack: () -> Unit,
    val onSearch: () -> Unit,
    val onOpenLine: (RouteRef) -> Unit,
    val onUpdate: () -> Unit,
)

@Composable
internal fun LinesContent(
    mode: TransportMode,
    state: LinesUiState,
    actions: LinesActions,
    modifier: Modifier = Modifier,
    stations: StationsList? = null,
) {
    val modeName = stringResource(mode.nameRes)
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            ScreenHeader(title = modeName, onBack = actions.onBack) {
                IconButton(onClick = actions.onSearch) {
                    Icon(painterResource(R.drawable.kit_ic_search), stringResource(R.string.kit_search_in, modeName))
                }
            }
        }
        when (state) {
            LinesUiState.Loading -> item { LoadingState() }

            is LinesUiState.NoLines -> item { NoStops(state.download, actions.onUpdate) }

            is LinesUiState.Found -> {
                item { TimetableStatus(state.status, state.refresh, actions.onUpdate) }
                if (stations != null) item { ListChips(stations) }
                if (stations?.isShown == true) {
                    stationGroups(stations)
                } else {
                    areaSections(state.lines, areaOf = { it.ref.area }) { lines ->
                        items(lines, key = { it.id }) { LineRow(it, onClick = { actions.onOpenLine(it.ref) }) }
                    }
                }
            }
        }
        item { DataAttribution(listOf(mode)) }
    }
}

@Composable
private fun ListChips(stations: StationsList) {
    ChipRow(
        labels = listOf(stringResource(R.string.kit_lines), stringResource(R.string.kit_stations)),
        selectedIndex = if (stations.isShown) 1 else 0,
        onChipClick = { index -> stations.onShow(index == 1) },
    )
}

@Composable
private fun LineRow(line: Route, onClick: () -> Unit) {
    ListCell(
        title = line.longName ?: stringResource(R.string.kit_line, line.displayName),
        leading = { RouteBadge(line) },
        trailing = alertCountOrNull(LocalActiveAlerts.current.about(line.ref)),
        onClick = onClick,
    )
}

@ThemePreviews
@Composable
private fun LinesPreview() {
    val lines = listOf("1" to "Pinar de Chamartin - Valdecarros", "6" to "Circular", "R" to "Opera - Principe Pio")
        .map { (name, ends) -> previewRoute(name, colour = null, TransportMode.METRO).copy(longName = ends) }
    val status = FeedStatus(
        mode = TransportMode.METRO,
        updatedAt = previewNow,
        hasLastUpdateFailed = false,
        isStale = false,
        hasTimetable = false,
    )
    TransporteMadridTheme {
        Surface {
            LinesContent(
                mode = TransportMode.METRO,
                state = LinesUiState.Found(lines, status, RefreshState.IDLE),
                actions = LinesActions({}, {}, {}, {}),
            )
        }
    }
}
