package com.vxmad.transport.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.ModeUiState
import com.vxmad.transport.R
import com.vxmad.transport.TransportModesViewModel
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.designsystem.theme.modeColors
import com.vxmad.transport.preloadOf
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.nameRes
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Instant
import com.vxmad.transport.feature.bikes.R as BikesR
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.transit.kit.R as KitR

/**
 * Starts with the search, and has a card for each transport: the modes, with the state of their timetables, the
 * bikes and the car parks. After them are the nearby stops, the service alerts and the fares. Until all the
 * timetables are downloaded, a card below the search has the progress.
 */
@Composable
fun HomeScreen(
    onSearchClick: () -> Unit,
    onNearbyClick: () -> Unit,
    onAlertsClick: () -> Unit,
    onBikesClick: () -> Unit,
    onParkingClick: () -> Unit,
    onFaresClick: () -> Unit,
    onModeClick: (TransportMode) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransportModesViewModel = koinViewModel(),
) {
    val modes by viewModel.modes.collectAsStateWithLifecycle()
    HomeContent(
        modes = modes,
        onModeClick = onModeClick,
        onSearchClick = onSearchClick,
        onNearbyClick = onNearbyClick,
        onAlertsClick = onAlertsClick,
        onBikesClick = onBikesClick,
        onParkingClick = onParkingClick,
        onFaresClick = onFaresClick,
        onRefresh = viewModel::refresh,
        onDownload = viewModel::downloadMissing,
        modifier = modifier,
    )
}

@Composable
internal fun HomeContent(
    modes: List<ModeUiState>,
    onModeClick: (TransportMode) -> Unit,
    onSearchClick: () -> Unit,
    onNearbyClick: () -> Unit,
    onAlertsClick: () -> Unit,
    onBikesClick: () -> Unit,
    onParkingClick: () -> Unit,
    onFaresClick: () -> Unit,
    onRefresh: (TransportMode) -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preload = preloadOf(modes)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = Spacing.medium),
    ) {
        item(key = "search") {
            SearchButton(
                onSearchClick,
                Modifier.padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.small),
            )
        }
        if (preload != null) item(key = "preload") { PreloadCard(preload, onDownload) }
        items(modes, key = { it.mode.name }) { state ->
            ModeCard(state, onClick = { onModeClick(state.mode) }, onRefresh = { onRefresh(state.mode) })
        }
        item(key = "bikes") {
            IconCard(
                BikesR.string.bikes_title,
                BikesR.drawable.bikes_ic_bike,
                onBikesClick,
                MaterialTheme.modeColors.bikes,
            )
        }
        item(key = "parking") {
            IconCard(
                CityR.string.parking_title,
                CityR.drawable.city_ic_parking,
                onParkingClick,
                MaterialTheme.modeColors.parking,
            )
        }
        item(key = "nearby") {
            IconCard(KitR.string.kit_nearby, KitR.drawable.kit_ic_my_location, onNearbyClick)
        }
        item(key = "alerts") { IconCard(KitR.string.kit_alerts, KitR.drawable.kit_ic_alert, onAlertsClick) }
        item(key = "fares") { IconCard(CityR.string.fares_title, CityR.drawable.city_ic_fares, onFaresClick) }
    }
}

/** Looks like the field of the search screen. */
@Composable
private fun SearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Icon(painterResource(KitR.drawable.kit_ic_search), contentDescription = null)
            Text(text = stringResource(R.string.home_search), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ModeCard(state: ModeUiState, onClick: () -> Unit, onRefresh: () -> Unit) {
    val name = stringResource(state.mode.nameRes)
    Column {
        HomeCard(
            title = name,
            badge = { ModeBadge(state.mode) },
            onClick = onClick,
            subtitle = timetableText(state),
            isStale = state.status?.isStale == true,
        )
        if (state.canRefresh) {
            TextButton(onClick = onRefresh, modifier = Modifier.padding(horizontal = Spacing.medium)) {
                Text(text = stringResource(R.string.timetable_refresh, name))
            }
        }
    }
}

/** Null while it is not known. */
@Composable
private fun timetableText(state: ModeUiState): String? = when (state.refresh) {
    null -> null
    RefreshState.WAITING -> stringResource(R.string.timetable_waiting)
    RefreshState.RUNNING -> stringResource(R.string.timetable_updating)
    RefreshState.IDLE -> state.status?.let { timetableText(it, state.usesMobileData) }
}

@Composable
private fun timetableText(status: FeedStatus, usesMobileData: Boolean): String {
    val date = status.updatedAt?.let { formatDateAndTime(it) }
    val hasFailed = status.hasLastUpdateFailed
    return when {
        date == null && hasFailed -> stringResource(R.string.timetable_missing_failed)
        date == null && usesMobileData -> stringResource(R.string.timetable_missing_any_network)
        date == null -> stringResource(R.string.timetable_missing)
        hasFailed -> stringResource(R.string.timetable_updated_failed, date)
        !status.hasTimetable -> stringResource(R.string.timetable_unpublished, date)
        else -> stringResource(R.string.timetable_updated, date)
    }
}

@ThemePreviews
@Composable
private fun HomeContentPreview() {
    val updated = Instant.parse("2026-12-25T11:30:00Z")
    TransporteMadridTheme {
        Surface {
            HomeContent(
                modes = listOf(
                    previewState(TransportMode.METRO, updatedAt = updated, hasTimetable = false),
                    previewState(TransportMode.CERCANIAS, updatedAt = updated),
                    previewState(TransportMode.EMT_BUS, updatedAt = updated, hasFailed = true),
                    previewState(TransportMode.INTERURBAN_BUS, updatedAt = null, refresh = RefreshState.RUNNING),
                ),
                onModeClick = {},
                onSearchClick = {},
                onNearbyClick = {},
                onAlertsClick = {},
                onBikesClick = {},
                onParkingClick = {},
                onFaresClick = {},
                onRefresh = {},
                onDownload = {},
            )
        }
    }
}

private fun previewState(
    mode: TransportMode,
    updatedAt: Instant?,
    hasFailed: Boolean = false,
    refresh: RefreshState = RefreshState.IDLE,
    hasTimetable: Boolean = true,
) = ModeUiState(mode, FeedStatus(mode, updatedAt, hasFailed, isStale = hasFailed, hasTimetable), refresh)
