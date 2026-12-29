package com.vxmad.transport.transit.kit.route

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.isOfMadrid
import com.vxmad.transport.core.designsystem.component.ChipFlow
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.FaresButton
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.alerts.AlertNotices
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.departures.TimetableStatus
import com.vxmad.transport.transit.kit.displayName
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.operatorRes
import com.vxmad.transport.transit.kit.timetable.MixedDaysNote
import com.vxmad.transport.transit.kit.timetable.NightNote
import com.vxmad.transport.transit.kit.timetable.TimetableRef
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * A line of any mode: its directions, its hours and its stops.
 *
 * [onShowOnMap] receives the direction that is chosen. Without it there is no button for the map, and
 * without [onOpenFares] there is none for the fares.
 */
@Composable
fun RouteScreen(
    route: RouteRef,
    onBack: () -> Unit,
    onOpenStop: (StopRef) -> Unit,
    onOpenTimetable: (TimetableRef) -> Unit,
    modifier: Modifier = Modifier,
    onShowOnMap: ((directionId: Int) -> Unit)? = null,
    onOpenFares: (() -> Unit)? = null,
    viewModel: RouteViewModel = koinViewModel { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RouteContent(
        mode = route.mode,
        state = state,
        actions = RouteActions(
            onBack = onBack,
            onOpenStop = onOpenStop,
            onOpenTimetable = onOpenTimetable,
            onUpdateTimetable = viewModel::updateTimetable,
            onShowOnMap = onShowOnMap,
            onOpenFares = onOpenFares,
        ),
        modifier = modifier,
    )
}

/** What the user can do in the screen of a line. */
internal class RouteActions(
    val onBack: () -> Unit,
    val onOpenStop: (StopRef) -> Unit,
    val onOpenTimetable: (TimetableRef) -> Unit,
    val onUpdateTimetable: () -> Unit,
    val onShowOnMap: ((directionId: Int) -> Unit)?,
    val onOpenFares: (() -> Unit)? = null,
)

@Composable
internal fun RouteContent(
    mode: TransportMode,
    state: RouteUiState,
    actions: RouteActions,
    modifier: Modifier = Modifier,
) {
    // The positions in the lists. A new timetable can have fewer.
    var chosenDirection by rememberSaveable { mutableIntStateOf(0) }
    var chosenBranch by rememberSaveable { mutableIntStateOf(0) }
    val found = state as? RouteUiState.Found
    val direction = found?.line?.directions?.let { it.getOrNull(chosenDirection) ?: it.firstOrNull() }
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item { RouteHeader(mode, found?.line?.route, direction, actions) }
        when (state) {
            RouteUiState.Loading -> item { LoadingState() }

            is RouteUiState.NoTimetable -> item { NoStops(state.download, actions.onUpdateTimetable) }

            RouteUiState.NotFound -> item { EmptyState(message = stringResource(R.string.kit_line_not_found)) }

            is RouteUiState.Found -> if (direction == null) {
                item { TimetableStatus(state.timetable, state.timetableRefresh, actions.onUpdateTimetable) }
                item { LineName(state.line.route, mainBranch = null) }
                item { AlertsAndFares(state.line.route, actions.onOpenFares) }
                item { EmptyState(message = stringResource(R.string.kit_line_without_trips)) }
            } else {
                val directions = state.line.directions
                val branch = direction.branches.getOrNull(chosenBranch) ?: direction.branches.first()
                item { TimetableStatus(state.timetable, state.timetableRefresh, actions.onUpdateTimetable) }
                item { LineName(state.line.route, direction.branches.first()) }
                item { AlertsAndFares(state.line.route, actions.onOpenFares) }
                if (directions.size > 1) {
                    item {
                        DirectionChoice(directions, direction) {
                            chosenDirection = it
                            chosenBranch = 0
                        }
                    }
                }
                val hasTimetable = state.timetable.hasTimetable
                if (hasTimetable) {
                    item { LineHours(direction) }
                    item { MixedDaysNote(state.line.route.ref.mode) }
                    item { NightNote(state.line.route) }
                }
                if (direction.branches.size > 1) {
                    item { BranchChoice(direction.branches, branch, onChoose = { chosenBranch = it }) }
                }
                stops(state.line.route, direction, branch, hasTimetable, actions)
            }
        }
    }
}

@Composable
private fun RouteHeader(mode: TransportMode, route: Route?, direction: DirectionUi?, actions: RouteActions) {
    val lineName = route?.let { stringResource(R.string.kit_line, it.displayName) }
    ScreenHeader(
        title = lineName ?: stringResource(mode.nameRes),
        onBack = actions.onBack,
        action = {
            if (lineName != null && direction != null && actions.onShowOnMap != null) {
                IconButton(onClick = { actions.onShowOnMap(direction.id) }) {
                    Icon(painterResource(R.drawable.kit_ic_place), stringResource(R.string.kit_show_on_map, lineName))
                }
            }
        },
    )
}

/** With the name of the operator or, without one, the ends of the line. [mainBranch] is null if it has no trips. */
@Composable
private fun LineName(route: Route, mainBranch: BranchUi?) {
    val kind = stringResource(if (route.isNight) R.string.kit_night_line else route.mode.nameRes)
    ListCell(
        title = route.longName ?: mainBranch?.let { branchName(it) } ?: route.displayName,
        subtitle = stringResource(R.string.kit_line_operator, kind, stringResource(route.mode.operatorRes)),
        leading = { RouteBadge(route) },
    )
}

@Composable
private fun AlertsAndFares(route: Route, onOpenFares: (() -> Unit)?) {
    Column {
        AlertNotices(LocalActiveAlerts.current.about(route.ref))
        // The app only has the fares of Madrid.
        if (onOpenFares != null && route.ref.isOfMadrid) FaresButton(onOpenFares)
    }
}

@Composable
private fun DirectionChoice(directions: List<DirectionUi>, selected: DirectionUi, onChoose: (index: Int) -> Unit) {
    val origins = originsOf(directions.map { it.branches.first().stops })
    ChipFlow(
        labels = directions.zip(origins) { direction, origin -> directionName(direction.destination, origin) },
        selectedIndex = directions.indexOf(selected),
        onChipClick = onChoose,
    )
}

private fun LazyListScope.stops(
    route: Route,
    direction: DirectionUi,
    branch: BranchUi,
    hasTimetable: Boolean,
    actions: RouteActions,
) {
    val stops = branch.stops
    item { SectionHeader(pluralStringResource(R.plurals.kit_line_stops, stops.size, stops.size)) }
    // Without keys: a line can go twice by the same stop.
    itemsIndexed(stops) { index, stop ->
        LineStopRow(
            stop = stop,
            route = route,
            isFirst = index == 0,
            isLast = index == stops.lastIndex,
            onClick = { actions.onOpenStop(stop.ref) },
            onOpenTimetable = {
                actions.onOpenTimetable(TimetableRef(route.ref, direction.id, stop.id))
            }.takeIf { hasTimetable && stop.id in direction.boardableStopIds },
        )
    }
}

@ThemePreviews
@Composable
private fun TrainLinePreview() = RoutePreview(previewLine())

@ThemePreviews
@Composable
private fun BranchedLinePreview() = RoutePreview(previewBranchedLine())

@Composable
private fun RoutePreview(line: LineUi) {
    TransporteMadridTheme {
        Surface {
            RouteContent(
                mode = line.route.mode,
                state = previewFound(line),
                actions = RouteActions({}, {}, {}, {}, onShowOnMap = {}),
            )
        }
    }
}
