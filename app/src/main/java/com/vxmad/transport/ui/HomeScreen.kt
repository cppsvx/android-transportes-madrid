package com.vxmad.transport.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.ModeUiState
import com.vxmad.transport.R
import com.vxmad.transport.TransportModesViewModel
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.component.StaleBadge
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.bikes.rememberFavouriteBikes
import com.vxmad.transport.feature.city.weather.WeatherCard
import com.vxmad.transport.flags.FeatureFlag
import com.vxmad.transport.flags.FeatureFlags
import com.vxmad.transport.preloadOf
import com.vxmad.transport.transit.kit.favourites.rememberFavouriteStops
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.nameRes
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import kotlin.time.Instant
import com.vxmad.transport.feature.bikes.R as BikesR
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.transit.kit.R as KitR

/**
 * Leads to the search, the nearby stops, the service alerts, the bikes, the car parks, the fares and the settings,
 * and has the favourite stops and bike stations, the weather, the transport modes and the state of their timetables.
 * Until all of them are downloaded, a card at the top has the progress.
 * The modes in [modeScreens] open their own screen.
 */
@Composable
fun HomeScreen(
    onSearchClick: () -> Unit,
    onNearbyClick: () -> Unit,
    onAlertsClick: () -> Unit,
    onBikesClick: () -> Unit,
    onParkingClick: () -> Unit,
    onFaresClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenBikeStation: (BikeStationRef) -> Unit,
    onOpenStop: (StopRef) -> Unit,
    modeScreens: Map<TransportMode, () -> Unit>,
    modifier: Modifier = Modifier,
    viewModel: TransportModesViewModel = koinViewModel(),
    flags: FeatureFlags = koinInject(),
) {
    val flagsOn by flags.on.collectAsStateWithLifecycle()
    val modes by viewModel.modes.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val favouriteStops = rememberFavouriteStops(listState, onOpenStop)
    val favouriteBikes = rememberFavouriteBikes(onOpenBikeStation)
    HomeContent(
        modes = modes,
        modeScreens = modeScreens,
        favourites = {
            favouriteStops()
            favouriteBikes()
        },
        weather = { if (FeatureFlag.HOME_WEATHER in flagsOn) WeatherCard() },
        onSearchClick = onSearchClick,
        onNearbyClick = onNearbyClick,
        onAlertsClick = onAlertsClick,
        onBikesClick = onBikesClick,
        onParkingClick = onParkingClick,
        onFaresClick = onFaresClick,
        onSettingsClick = onSettingsClick,
        onRefresh = viewModel::refresh,
        onDownload = viewModel::downloadMissing,
        modifier = modifier,
        listState = listState,
    )
}

@Composable
private fun HomeContent(
    modes: List<ModeUiState>,
    modeScreens: Map<TransportMode, () -> Unit>,
    favourites: LazyListScope.() -> Unit,
    weather: @Composable () -> Unit,
    onSearchClick: () -> Unit,
    onNearbyClick: () -> Unit,
    onAlertsClick: () -> Unit,
    onBikesClick: () -> Unit,
    onParkingClick: () -> Unit,
    onFaresClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onRefresh: (TransportMode) -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val preload = preloadOf(modes)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(vertical = Spacing.medium),
    ) {
        item { HomeTitle(onSettingsClick) }
        if (preload != null) item(key = "preload") { PreloadCard(preload, onDownload) }
        item {
            Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                HomeButton(R.string.home_search, KitR.drawable.kit_ic_search, onSearchClick)
                HomeButton(KitR.string.kit_nearby, KitR.drawable.kit_ic_my_location, onNearbyClick)
                HomeButton(KitR.string.kit_alerts, KitR.drawable.kit_ic_alert, onAlertsClick)
                HomeButton(BikesR.string.bikes_title, BikesR.drawable.bikes_ic_bike, onBikesClick)
                HomeButton(CityR.string.parking_title, CityR.drawable.city_ic_parking, onParkingClick)
                HomeButton(CityR.string.fares_title, CityR.drawable.city_ic_fares, onFaresClick)
            }
        }
        favourites()
        item { weather() }
        item { SectionHeader(stringResource(R.string.home_timetables)) }
        items(modes, key = { it.mode.name }) { state ->
            Column { TransportModeRow(state, modeScreens[state.mode], onRefresh = { onRefresh(state.mode) }) }
        }
    }
}

@Composable
private fun HomeTitle(onSettingsClick: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = Spacing.medium, end = Spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.tab_home),
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        IconButton(onClick = onSettingsClick) {
            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title))
        }
    }
}

/** Looks like the field of the search screen. */
@Composable
private fun HomeButton(@StringRes textRes: Int, @DrawableRes iconRes: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Icon(painterResource(iconRes), contentDescription = null)
            Text(text = stringResource(textRes), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun TransportModeRow(state: ModeUiState, onOpen: (() -> Unit)?, onRefresh: () -> Unit) {
    val name = stringResource(state.mode.nameRes)
    ListCell(
        title = name,
        subtitle = timetableText(state),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.status?.isStale == true) StaleBadge()
                if (onOpen != null) Icon(painterResource(KitR.drawable.kit_ic_chevron_right), contentDescription = null)
            }
        },
        onClick = onOpen,
    )
    if (state.canRefresh) {
        TextButton(onClick = onRefresh, modifier = Modifier.padding(horizontal = Spacing.small)) {
            Text(text = stringResource(R.string.timetable_refresh, name))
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
                modeScreens = mapOf(TransportMode.METRO to {}),
                favourites = {},
                weather = {},
                onSearchClick = {},
                onNearbyClick = {},
                onAlertsClick = {},
                onBikesClick = {},
                onParkingClick = {},
                onFaresClick = {},
                onSettingsClick = {},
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
