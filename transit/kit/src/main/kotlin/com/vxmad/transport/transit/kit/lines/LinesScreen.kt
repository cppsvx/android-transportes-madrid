package com.vxmad.transport.transit.kit.lines

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.departures.TimetableStatus
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.displayName
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewRoute
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Every line of a mode. [onSearch] opens the search of its stops. */
@Composable
fun LinesScreen(
    mode: TransportMode,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LinesViewModel = koinViewModel { parametersOf(mode) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LinesContent(mode, state, LinesActions(onBack, onSearch, onOpenLine, onUpdate = viewModel::update), modifier)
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

            is LinesUiState.NoLines -> item { NoStops(state.isDownloading, actions.onUpdate) }

            is LinesUiState.Found -> {
                item { TimetableStatus(state.status, state.refresh, actions.onUpdate) }
                items(state.lines, key = { it.id }) { LineRow(it, onClick = { actions.onOpenLine(it.ref) }) }
            }
        }
        item { DataAttribution(listOf(mode)) }
    }
}

@Composable
private fun LineRow(line: Route, onClick: () -> Unit) {
    ListCell(
        title = line.longName ?: stringResource(R.string.kit_line, line.displayName),
        leading = { RouteBadge(line) },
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
