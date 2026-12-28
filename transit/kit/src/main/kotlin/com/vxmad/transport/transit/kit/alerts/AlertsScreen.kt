package com.vxmad.transport.transit.kit.alerts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.CercaniasArea
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertsState
import com.vxmad.transport.core.common.alerts.ModeAlerts
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.RefreshableContent
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.areaSections
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.nameRes
import org.koin.androidx.compose.koinViewModel

/** The service alerts of each mode that publishes them. */
@Composable
fun AlertsScreen(
    onBack: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    onOpenStop: (StopRef) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AlertsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AlertsContent(
        state = state,
        actions = AlertsActions(
            onBack = onBack,
            onOpenLine = onOpenLine,
            onOpenStop = onOpenStop,
            onRefresh = viewModel::refresh,
            onDownloadTimetable = viewModel::downloadTimetable,
            onChooseCity = viewModel::chooseCity,
        ),
        modifier = modifier,
    )
}

/** What the user can do in the list of alerts. */
internal class AlertsActions(
    val onBack: () -> Unit,
    val onOpenLine: (RouteRef) -> Unit,
    val onOpenStop: (StopRef) -> Unit,
    val onRefresh: () -> Unit,
    val onDownloadTimetable: (TransportMode) -> Unit,
    /** Null is all of them. */
    val onChooseCity: (CercaniasArea?) -> Unit,
)

@Composable
internal fun AlertsContent(state: AlertsUiState?, actions: AlertsActions, modifier: Modifier = Modifier) {
    // Each city starts at the top of its list.
    val listState = rememberSaveable(state?.city, saver = LazyListState.Saver) { LazyListState() }
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.kit_alerts), onBack = actions.onBack) {
            IconButton(onClick = actions.onRefresh) {
                Icon(painterResource(R.drawable.kit_ic_refresh), stringResource(R.string.kit_alerts_refresh))
            }
        }
        if (state != null) CityChips(state.cities, state.city, actions.onChooseCity)
        RefreshableContent(state?.isRefreshing == true, actions.onRefresh, Modifier.weight(1f)) {
            LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
                if (state == null) {
                    item { LoadingState() }
                } else {
                    state.modes.forEach { alertsOf(it, state, actions) }
                    item { Sources(state.modes.map { it.mode }) }
                }
            }
        }
    }
}

/** With only one city there is nothing to choose, unless it is already chosen. */
@Composable
private fun CityChips(cities: List<CercaniasArea>, chosen: CercaniasArea?, onChoose: (CercaniasArea?) -> Unit) {
    if (cities.size < 2 && chosen == null) return
    val choices = listOf(null) + cities
    ChipRow(
        labels = choices.map { it?.label ?: stringResource(R.string.kit_alerts_all_cities) },
        selectedIndex = choices.indexOf(chosen),
        onChipClick = { onChoose(choices[it]) },
    )
}

private fun LazyListScope.alertsOf(mode: ModeAlerts, state: AlertsUiState, actions: AlertsActions) {
    item { SectionHeader(stringResource(mode.mode.nameRes)) }
    when (mode.state) {
        AlertsState.LOADING -> item { LoadingState() }

        AlertsState.NO_TIMETABLE -> item {
            val download = state.downloads[mode.mode] ?: RefreshState.IDLE
            NoStops(download, onDownload = { actions.onDownloadTimetable(mode.mode) })
        }

        AlertsState.UNAVAILABLE -> item {
            ErrorState(stringResource(R.string.kit_alerts_unavailable), actions.onRefresh)
        }

        AlertsState.LOADED -> {
            val updatedAt = checkNotNull(mode.updatedAt)
            item { Note(stringResource(R.string.kit_alerts_updated, formatDateAndTime(updatedAt))) }
            val alerts = mode.alerts.filter(state::isShown)
            if (alerts.isEmpty()) item { EmptyState(stringResource(R.string.kit_alerts_none)) }
            areaSections(alerts, state::areaOf) { ofArea ->
                items(ofArea) { AlertItem(it, updatedAt, actions.onOpenLine, actions.onOpenStop) }
            }
        }
    }
}

/** The modes that are missing are named, so that nobody thinks that they work without problems. */
@Composable
private fun Sources(modes: List<TransportMode>) {
    val others = (TransportMode.entries - modes.toSet()).map { stringResource(it.nameRes) }
    Column(Modifier.padding(vertical = Spacing.medium)) {
        Note(stringResource(R.string.kit_alerts_texts))
        if (others.isNotEmpty()) Note(stringResource(R.string.kit_alerts_unpublished, others.joinToString()))
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@ThemePreviews
@Composable
private fun AlertsPreview() = AlertsPreview(
    ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, previewAlerts(), previewNow),
)

@ThemePreviews
@Composable
private fun NoAlertsPreview() = AlertsPreview(
    ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, updatedAt = previewNow),
)

@ThemePreviews
@Composable
private fun OfflineAlertsPreview() = AlertsPreview(ModeAlerts(TransportMode.CERCANIAS, AlertsState.UNAVAILABLE))

@Composable
private fun AlertsPreview(alerts: ModeAlerts) {
    TransporteMadridTheme {
        Surface { AlertsContent(AlertsUiState(listOf(alerts)), AlertsActions({}, {}, {}, {}, {}, {})) }
    }
}
