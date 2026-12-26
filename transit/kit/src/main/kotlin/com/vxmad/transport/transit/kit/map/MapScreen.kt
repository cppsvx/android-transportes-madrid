package com.vxmad.transport.transit.kit.map

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.MapColours
import com.vxmad.transport.core.map.MyLocation
import com.vxmad.transport.core.map.StopsMap
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.accent
import com.vxmad.transport.transit.kit.location.LocationProblemBanner
import com.vxmad.transport.transit.kit.location.locationProblem
import com.vxmad.transport.transit.kit.location.rememberLocation
import com.vxmad.transport.transit.kit.location.rememberLocationAccess
import com.vxmad.transport.transit.kit.nameRes
import org.koin.androidx.compose.koinViewModel

internal val stopRefSaver: Saver<StopRef?, Any> = listSaver(
    save = { stop -> stop?.let { listOf(it.mode.name, it.id) }.orEmpty() },
    restore = { (mode, id) -> StopRef(TransportMode.valueOf(mode), id) },
)

/**
 * The stops of every mode on a map, or those of the mode that the user chooses. A tap on one shows its
 * next departures. If the user allows it, they are on the map too, and a button makes the map follow them.
 *
 * With [focus], the map opens over that stop, only with its mode, and [onBack] returns to the screen that asked for it.
 * With [onChoosePlace], the map is to choose a place, which is its centre.
 */
@Composable
fun MapScreen(
    onOpenRoute: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
    focus: StopRef? = null,
    onBack: (() -> Unit)? = null,
    onChoosePlace: ((GeoPoint) -> Unit)? = null,
    viewModel: MapViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(focus?.mode) }
    var openStop by rememberSaveable(stateSaver = stopRefSaver) { mutableStateOf(null) }
    LaunchedEffect(mode) { viewModel.show(mode?.let(::listOf) ?: TransportMode.entries) }

    val access = rememberLocationAccess()
    var isFollowing by rememberSaveable { mutableStateOf(false) }
    val location = rememberLocation(access.permission, isNeeded = true)
    // Only if the user wants to use the location.
    val problem = if (isFollowing) locationProblem(access, location) else null

    MapContent(
        state = state,
        mode = mode,
        onSelectMode = { mode = it },
        onDownload = viewModel::downloadStops,
        modifier = modifier,
        titleRes = if (onChoosePlace != null) R.string.kit_nearby_choose_title else R.string.kit_map,
        onBack = onBack,
        notice = { if (problem != null) LocationProblemBanner(problem, onDismiss = { isFollowing = false }) },
    ) { stops ->
        StopsMap(
            stops = stops,
            colours = mapColours(),
            onStopClick = { openStop = it },
            modifier = Modifier.fillMaxSize(),
            focus = remember(stops, focus) { focus?.let { stops.find { stop -> stop.ref == it } } },
            me = MyLocation(
                location = (location as? LocationState.Found)?.location,
                isFollowed = isFollowing,
                onLeave = { isFollowing = false },
            ),
            onChoosePlace = onChoosePlace,
        ) {
            FollowButton(
                isFollowing = isFollowing && location is LocationState.Found,
                isSearching = isFollowing && location == LocationState.Searching,
                onClick = {
                    isFollowing = true
                    if (!access.permission.isGranted) access.request()
                },
            )
        }
    }
    openStop?.let { stop -> StopSheet(stop, onDismiss = { openStop = null }, onOpenRoute = onOpenRoute) }
}

@Composable
internal fun mapColours() = MapColours(
    modes = TransportMode.entries.associateWith { it.accent },
    // Not the primary colour, which is too similar to that of EMT.
    mixed = ModeAccent(MaterialTheme.colorScheme.inverseSurface, MaterialTheme.colorScheme.inverseOnSurface),
)

/**
 * A null [mode] is all of them. [map] draws the stops; it is a parameter because the real one cannot run
 * in previews and tests. [notice] goes over it.
 */
@Composable
internal fun MapContent(
    state: MapUiState,
    mode: TransportMode?,
    onSelectMode: (TransportMode?) -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes titleRes: Int = R.string.kit_map,
    onBack: (() -> Unit)? = null,
    notice: @Composable () -> Unit = {},
    map: @Composable (List<Stop>) -> Unit,
) {
    val options = listOf(null) + TransportMode.entries
    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) ScreenHeader(title = stringResource(titleRes), onBack = onBack)
        ChipRow(
            labels = options.map { stringResource(it?.nameRes ?: R.string.kit_map_all) },
            selectedIndex = options.indexOf(mode),
            onChipClick = { onSelectMode(options[it]) },
        )
        if (state is MapUiState.Found) {
            notice()
            Box(modifier = Modifier.weight(1f)) { map(state.stops) }
            DataAttribution(state.modes)
        } else {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                NoMap(state, onDownload)
            }
        }
    }
}

/** Why there is no map. */
@Composable
private fun NoMap(state: MapUiState, onDownload: () -> Unit) {
    when (state) {
        MapUiState.Loading -> LoadingState()

        is MapUiState.Unavailable ->
            EmptyState(message = stringResource(R.string.kit_map_unavailable, stringResource(state.mode.nameRes)))

        is MapUiState.NoStops -> NoStops(state.isDownloading, onDownload)

        is MapUiState.Found -> Unit
    }
}

@ThemePreviews
@Composable
private fun UnavailableMapPreview() = MapPreview(MapUiState.Unavailable(TransportMode.METRO))

@ThemePreviews
@Composable
private fun NoStopsMapPreview() = MapPreview(MapUiState.NoStops(isDownloading = false))

@Composable
private fun MapPreview(state: MapUiState) {
    TransporteMadridTheme {
        Surface {
            MapContent(state, TransportMode.METRO, onSelectMode = {}, onDownload = {}, onBack = {}) {}
        }
    }
}
