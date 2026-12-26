package com.vxmad.transport.transit.kit.timetable

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.lines.DayTimetable
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.common.lines.LineDeparture
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.ChipFlow
import com.vxmad.transport.core.designsystem.component.EmptyState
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
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.route.nameRes
import com.vxmad.transport.transit.kit.route.previewMonday
import com.vxmad.transport.transit.kit.stopDetails
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Duration.Companion.minutes

/** The timetable of a line at a stop, for each type of day. */
@Composable
fun TimetableScreen(
    timetable: TimetableRef,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TimetableViewModel = koinViewModel { parametersOf(timetable) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TimetableContent(
        mode = timetable.route.mode,
        state = state,
        onBack = onBack,
        onUpdateTimetable = viewModel::updateTimetable,
        modifier = modifier,
    )
}

@Composable
internal fun TimetableContent(
    mode: TransportMode,
    state: TimetableUiState,
    onBack: () -> Unit,
    onUpdateTimetable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Null until the user chooses one: it is that of today.
    var chosenType by rememberSaveable { mutableStateOf<DayType?>(null) }
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            val stopName = (state as? TimetableUiState.Found)?.timetable?.stop?.name
            ScreenHeader(title = stopName ?: stringResource(mode.nameRes), onBack = onBack)
        }
        when (state) {
            TimetableUiState.Loading -> item { LoadingState() }

            is TimetableUiState.NoTimetable -> item { NoStops(state.isDownloading, onUpdateTimetable) }

            TimetableUiState.NotFound -> item {
                EmptyState(message = stringResource(R.string.kit_timetable_not_found))
            }

            is TimetableUiState.Found -> {
                val types = state.timetable.days.keys.toList()
                val type = (chosenType ?: state.today).takeIf { it in types } ?: types.firstOrNull()
                item { TimetableStatus(state.status, state.refresh, onUpdateTimetable) }
                item { TimetableTitle(state.timetable) }
                item {
                    ChipFlow(
                        labels = types.map { stringResource(it.nameRes) },
                        selectedIndex = types.indexOf(type),
                        onChipClick = { chosenType = types[it] },
                    )
                }
                item { MixedDaysNote(mode) }
                item { NightNote(state.timetable.route) }
                state.timetable.days[type]?.let { table(it) }
            }
        }
        item { DataAttribution(listOf(mode)) }
    }
}

@Composable
private fun TimetableTitle(timetable: StopTimetableUi) {
    ListCell(
        title = stringResource(R.string.kit_direction_to, timetable.destination),
        subtitle = stopDetails(timetable.stop),
        leading = { RouteBadge(timetable.route) },
    )
}

private fun LazyListScope.table(table: DayTable) {
    if (table.hours.isEmpty()) {
        item { EmptyState(message = stringResource(R.string.kit_line_no_service)) }
        return
    }
    item { TableNotes(table) }
    items(table.hours) { HourOfTable(it) }
}

@ThemePreviews
@Composable
private fun TimetablePreview() {
    TransporteMadridTheme {
        Surface {
            TimetableContent(
                mode = TransportMode.CERCANIAS,
                state = previewTimetableFound(),
                onBack = {},
                onUpdateTimetable = {},
            )
        }
    }
}

/** For previews and tests. From 22:05 to 00:20, and one of every three trains ends at Fuenlabrada. */
internal fun previewTimetableFound(): TimetableUiState.Found {
    val times = generateSequence(1325.minutes) { it + 15.minutes }.takeWhile { it <= 1460.minutes }
    val departures = times.mapIndexed { index, time ->
        LineDeparture(time, lastStopId = if (index % 3 == 1) "Fuenlabrada" else "Humanes")
    }
    val weekday = DayTimetable(previewMonday, departures.toList())
    return TimetableUiState.Found(
        timetable = StopTimetableUi(
            route = previewRoute("C5", colour = 0xFECB00),
            stop = previewStop(TransportMode.CERCANIAS, "Embajadores"),
            destination = "Humanes",
            days = mapOf(
                DayType.WEEKDAY to weekday.toTable { it },
                DayType.SUNDAY to weekday.copy(departures = emptyList()).toTable { it },
            ),
        ),
        status = FeedStatus(TransportMode.CERCANIAS, previewNow, hasLastUpdateFailed = false, isStale = false),
        refresh = RefreshState.IDLE,
        today = DayType.WEEKDAY,
    )
}
