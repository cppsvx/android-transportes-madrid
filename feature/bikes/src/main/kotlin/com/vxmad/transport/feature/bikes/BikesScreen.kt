package com.vxmad.transport.feature.bikes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.RefreshableContent
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.BikesMap
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.solve
import com.vxmad.transport.transit.kit.map.rememberFollowing
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Instant
import com.vxmad.transport.transit.kit.R as KitR

/** The two ways to see the stations. */
internal enum class BikesView(@param:StringRes val labelRes: Int) {
    MAP(R.string.bikes_view_map),
    LIST(R.string.bikes_view_list),
}

private val stationRefSaver: Saver<BikeStationRef?, Any> = listSaver(
    save = { station -> station?.let { listOf(it.system.name, it.id) }.orEmpty() },
    restore = { (system, id) -> BikeStationRef(BikeSystem.valueOf(system), id) },
)

/**
 * The stations of the bike sharing systems, with the bikes and the docks that they have now, on a map or
 * in a list. With the location of the user, the nearest ones go first in the list.
 */
@Composable
fun BikesScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: BikesViewModel = koinViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var view by rememberSaveable { mutableStateOf(BikesView.MAP) }
    var openStation by rememberSaveable(stateSaver = stationRefSaver) { mutableStateOf(null) }
    val following = rememberFollowing()
    val place = following.location?.place

    BikesContent(
        state = state,
        view = view,
        user = BikesUser(place, following.problem, canAsk = !following.access.permission.isGranted),
        actions = BikesActions(
            onBack = onBack,
            onRefresh = viewModel::refresh,
            onSelectView = { view = it },
            onOpenStation = { openStation = it },
            onUseLocation = following.access.request,
            onSolve = context::solve,
        ),
        modifier = modifier,
        notice = { following.Notice() },
    ) { stations ->
        BikesMap(
            stations = stations,
            colours = levelAccents(),
            onStationClick = { openStation = it },
            modifier = Modifier.fillMaxSize(),
            me = following.me,
            buttons = { following.Button() },
        )
    }
    state?.stations?.find { it.ref == openStation }?.let { station ->
        BikeStationSheet(
            nearby = station.from(place),
            updatedAt = state?.systems?.find { it.system == station.ref.system }?.updatedAt,
            onDismiss = { openStation = null },
        )
    }
}

/** What is known about the user: where they are, or why it is not known. */
internal data class BikesUser(
    val place: GeoPoint? = null,
    val problem: LocationProblem? = null,
    /** Whether the app has to ask for the permission. */
    val canAsk: Boolean = false,
)

/** What the user can do with the stations. */
internal class BikesActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onSelectView: (BikesView) -> Unit = {},
    val onOpenStation: (BikeStationRef) -> Unit = {},
    val onUseLocation: () -> Unit = {},
    val onSolve: (LocationProblem) -> Unit = {},
)

/**
 * [map] draws the stations; it is a parameter because the real one cannot run in previews and tests.
 * [notice] goes over it.
 */
@Composable
internal fun BikesContent(
    state: BikesUiState?,
    view: BikesView,
    user: BikesUser,
    actions: BikesActions,
    modifier: Modifier = Modifier,
    notice: @Composable () -> Unit = {},
    map: @Composable (List<GenericBikeStation>) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.bikes_title), onBack = actions.onBack) {
            IconButton(onClick = actions.onRefresh) {
                Icon(painterResource(KitR.drawable.kit_ic_refresh), stringResource(R.string.bikes_refresh))
            }
        }
        ChipRow(
            labels = BikesView.entries.map { stringResource(it.labelRes) },
            selectedIndex = view.ordinal,
            onChipClick = { actions.onSelectView(BikesView.entries[it]) },
        )
        when {
            state == null || state.stations.isEmpty() ->
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { NoStations(state, actions) }

            view == BikesView.MAP -> {
                notice()
                Box(Modifier.weight(1f)) { map(state.stations) }
                BikeLevelLegend()
                BikesAttribution(state.systems.map { it.system })
            }

            else -> RefreshableContent(state.isRefreshing, actions.onRefresh, Modifier.weight(1f)) {
                BikesList(state, user, actions)
            }
        }
    }
}

/** Why there are no stations. */
@Composable
private fun NoStations(state: BikesUiState?, actions: BikesActions) {
    if (state == null || state.systems.any { it.state == BikesState.LOADING }) {
        LoadingState()
    } else {
        ErrorState(stringResource(R.string.bikes_unavailable), actions.onRefresh)
    }
}

@Composable
private fun BikesList(state: BikesUiState, user: BikesUser, actions: BikesActions) {
    val stations = remember(state.stations, user.place) { state.stations.nearestTo(user.place) }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { state.systems.mapNotNull { it.updatedAt }.minOrNull()?.let { UpdatedAt(it) } }
        item { NearestFirst(user, actions) }
        // Without keys: with them, the list would scroll after a station that changes its place.
        items(stations) { BikeStationRow(it, onClick = { actions.onOpenStation(it.station.ref) }) }
        item { BikesAttribution(state.systems.map { it.system }) }
    }
}

@Composable
private fun UpdatedAt(time: Instant) {
    Text(
        text = stringResource(R.string.bikes_updated, formatDateAndTime(time)),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** The way to have the nearest stations first, if they are not. */
@Composable
private fun NearestFirst(user: BikesUser, actions: BikesActions) {
    when {
        user.place != null -> Unit

        user.problem != null -> WarningBanner(
            message = stringResource(user.problem.messageRes),
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        ) {
            BannerButton(stringResource(user.problem.solutionRes), onClick = { actions.onSolve(user.problem) })
        }

        user.canAsk -> TextButton(actions.onUseLocation, Modifier.padding(horizontal = Spacing.small)) {
            Text(stringResource(R.string.bikes_nearest_first))
        }
    }
}

/** For previews and tests. */
internal fun previewBikes() = SystemBikes(
    system = BikeSystem.BICIMAD,
    state = BikesState.LOADED,
    stations = previewStations(),
    updatedAt = Instant.parse("2026-12-27T11:30:00Z"),
)

@ThemePreviews
@Composable
private fun BikesPreview() = BikesPreview(previewBikes(), BikesUser(previewStations().first().place))

@ThemePreviews
@Composable
private fun BikesWithoutLocationPreview() = BikesPreview(previewBikes(), BikesUser(problem = LocationProblem.DENIED))

@ThemePreviews
@Composable
private fun NoBikesPreview() = BikesPreview(SystemBikes(BikeSystem.BICIMAD, BikesState.UNAVAILABLE), BikesUser())

@Composable
private fun BikesPreview(bikes: SystemBikes, user: BikesUser) {
    TransporteMadridTheme {
        Surface { BikesContent(BikesUiState(listOf(bikes)), BikesView.LIST, user, BikesActions()) {} }
    }
}
