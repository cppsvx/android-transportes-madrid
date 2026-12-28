package com.vxmad.transport.transit.kit.stop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.RefreshableContent
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.FaresButton
import com.vxmad.transport.transit.kit.FavouriteButton
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.alerts.AlertNotices
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.departures.DepartureAnnouncement
import com.vxmad.transport.transit.kit.departures.DepartureRow
import com.vxmad.transport.transit.kit.departures.DeparturesStatus
import com.vxmad.transport.transit.kit.departures.DeparturesUiState
import com.vxmad.transport.transit.kit.departures.DirectionChips
import com.vxmad.transport.transit.kit.departures.TimetableStatus
import com.vxmad.transport.transit.kit.departures.departuresPeriod
import com.vxmad.transport.transit.kit.departures.previewDepartures
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.timetable.MixedDaysNote
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** A stop or station of any mode, and what leaves from it. Without [onOpenFares] there is no button for the fares. */
@Composable
fun StopScreen(
    stop: StopRef,
    onBack: () -> Unit,
    onOpenRoute: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
    onOpenFares: (() -> Unit)? = null,
    viewModel: StopViewModel = koinViewModel { parametersOf(stop) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val departures by viewModel.departures.collectAsStateWithLifecycle()
    StopContent(
        mode = stop.mode,
        state = state,
        departures = departures,
        actions = StopActions(
            onBack = onBack,
            onOpenRoute = onOpenRoute,
            onToggleFavourite = viewModel::toggleFavourite,
            onRefresh = viewModel::refreshDepartures,
            onUpdateTimetable = viewModel::updateTimetable,
            onSelectDirection = viewModel::selectDirection,
            onOpenFares = onOpenFares,
        ),
        modifier = modifier,
    )
}

@Composable
internal fun StopContent(
    mode: TransportMode,
    state: StopUiState,
    departures: DeparturesUiState?,
    actions: StopActions,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val content = @Composable {
        LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            item { StopHeader(mode, state as? StopUiState.Found, actions) }
            stopItems(mode, state, departures, actions)
        }
    }
    if (state is StopUiState.Found && departures?.timetable?.hasTimetable == true) {
        RefreshableContent(departures.isRefreshing, actions.onRefresh, modifier) {
            content()
            DepartureAnnouncement(departures.board.lines(state.directionId).firstOrNull(), departures.now)
        }
    } else {
        Box(modifier) { content() }
    }
}

/** What is known about a stop, without its name. The map shows it too. */
internal fun LazyListScope.stopItems(
    mode: TransportMode,
    state: StopUiState,
    departures: DeparturesUiState?,
    actions: StopActions,
) {
    when (state) {
        StopUiState.Loading -> item { LoadingState() }
        is StopUiState.NoTimetable -> item { NoStops(state.download, actions.onUpdateTimetable) }
        StopUiState.NotFound -> item { EmptyState(message = stringResource(R.string.kit_stop_not_found)) }
        is StopUiState.Found -> departures(state, departures, actions)
    }
    item { DataAttribution(listOf(mode)) }
}

@Composable
private fun StopHeader(mode: TransportMode, found: StopUiState.Found?, actions: StopActions) {
    ScreenHeader(
        title = found?.stop?.name ?: stringResource(mode.nameRes),
        onBack = actions.onBack,
        action = {
            if (found != null) FavouriteButton(found.stop.name, found.isFavourite, actions.onToggleFavourite)
        },
    )
}

private fun LazyListScope.departures(
    found: StopUiState.Found,
    departures: DeparturesUiState?,
    actions: StopActions,
) {
    val mode = found.stop.mode
    item { StopInfo(found.stop, found.lines, actions.onOpenRoute) }
    actions.onOpenFares?.let { item { FaresButton(it) } }
    item { AlertNotices(LocalActiveAlerts.current.about(found.stop.ref)) }
    if (departures == null) {
        item { LoadingState() }
        return
    }
    if (!departures.timetable.hasTimetable) {
        item { TimetableStatus(departures.timetable, found.timetableRefresh, actions.onUpdateTimetable) }
        return
    }
    item { DeparturesStatus(departures, found.timetableRefresh, actions.onRefresh, actions.onUpdateTimetable) }
    val directions = departures.board.directions
    if (directions.size > 1) {
        item { DirectionChips(directions, found.directionId, actions.onSelectDirection) }
    }
    val lines = departures.board.lines(found.directionId)
    item { if (lines.isEmpty()) NoDepartures() else MixedDaysNote(mode) }
    items(lines) { line ->
        val alerts = line.route?.let { LocalActiveAlerts.current.about(it.ref, found.stop.ref) }.orEmpty()
        DepartureRow(mode, line, departures.now, alerts = alerts)
    }
}

@Composable
private fun NoDepartures() {
    val hours = departuresPeriod.inWholeHours.toInt()
    EmptyState(message = pluralStringResource(R.plurals.kit_departures_none, hours, hours))
}

@ThemePreviews
@Composable
private fun LiveStopPreview() = StopPreview(previewDepartures())

@ThemePreviews
@Composable
private fun OfflineStopPreview() =
    StopPreview(previewDepartures(RealTimeState.UNAVAILABLE, isTimetableStale = true))

@ThemePreviews
@Composable
private fun EmptyStopPreview() = StopPreview(previewDepartures(departures = emptyList()))

@Composable
private fun StopPreview(departures: DeparturesUiState) {
    val stop = previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías")
    TransporteMadridTheme {
        Surface {
            StopContent(
                mode = stop.mode,
                state = StopUiState.Found(stop, isFavourite = true, RefreshState.IDLE),
                departures = departures,
                actions = StopActions({}, {}, {}, {}, {}, {}),
            )
        }
    }
}
