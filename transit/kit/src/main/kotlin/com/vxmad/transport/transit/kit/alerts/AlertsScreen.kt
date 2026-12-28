package com.vxmad.transport.transit.kit.alerts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertsState
import com.vxmad.transport.core.common.alerts.ModeAlerts
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.RefreshableContent
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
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
        actions = AlertsActions(onBack, onOpenLine, onOpenStop, viewModel::refresh, viewModel::downloadTimetable),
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
)

@Composable
internal fun AlertsContent(state: AlertsUiState?, actions: AlertsActions, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.kit_alerts), onBack = actions.onBack) {
            IconButton(onClick = actions.onRefresh) {
                Icon(painterResource(R.drawable.kit_ic_refresh), stringResource(R.string.kit_alerts_refresh))
            }
        }
        RefreshableContent(state?.isRefreshing == true, actions.onRefresh, Modifier.weight(1f)) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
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
            if (mode.alerts.isEmpty()) item { EmptyState(stringResource(R.string.kit_alerts_none)) }
            areaSections(mode.alerts, state::areaOf) { alerts ->
                items(alerts) { AlertItem(it, updatedAt, actions.onOpenLine, actions.onOpenStop) }
            }
        }
    }
}

/** The modes that are missing are named, so that nobody thinks that they work without problems. */
@Composable
private fun Sources(modes: List<TransportMode>) {
    val others = (TransportMode.entries - modes.toSet()).map { stringResource(it.nameRes) }
    Column(Modifier.padding(top = Spacing.medium)) {
        Note(stringResource(R.string.kit_alerts_texts))
        if (others.isNotEmpty()) Note(stringResource(R.string.kit_alerts_unpublished, others.joinToString()))
        DataAttribution(modes)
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
        Surface { AlertsContent(AlertsUiState(listOf(alerts)), AlertsActions({}, {}, {}, {}, {})) }
    }
}
