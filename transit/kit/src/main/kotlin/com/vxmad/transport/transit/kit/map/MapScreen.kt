package com.vxmad.transport.transit.kit.map

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.MapColours
import com.vxmad.transport.core.map.StopsMap
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.NoStopsBanner
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.accent
import org.koin.androidx.compose.koinViewModel

internal val stopRefSaver: Saver<StopRef?, Any> = listSaver(
    save = { stop -> stop?.let { listOf(it.mode.name, it.id) }.orEmpty() },
    restore = { (mode, id) -> StopRef(TransportMode.valueOf(mode), id) },
)

/** Not a [listSaver], which forgets an empty list: the user can remove every layer. */
private val layersSaver: Saver<Set<TransportMode>, Any> = Saver(
    save = { layers -> ArrayList(layers.map { it.name }) },
    restore = { names -> (names as List<*>).map { TransportMode.valueOf(it as String) }.toSet() },
)

/** The notices take at most the height of the screen divided by this. */
private const val NOTICES_PART = 3

/**
 * The stops of every mode on a map. Each mode is a layer that the user can remove and add with a button. A tap
 * on a stop shows its next departures. If the user allows it, they are on the map too, and a button makes the
 * map follow them.
 *
 * It opens only with the stops of [startMode], if there is one.
 * With [focus], the map opens over that stop, only with its mode, and [onBack] returns to the screen that asked for it.
 * With [onChoosePlace], the map is to choose a place, which is its centre. [chooseLabel] is the text of the
 * button; without it, the button offers the stops of that place.
 * The [places] are more layers, which are off at first.
 */
@Composable
fun MapScreen(
    onOpenRoute: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
    startMode: TransportMode? = null,
    focus: StopRef? = null,
    onBack: (() -> Unit)? = null,
    onChoosePlace: ((GeoPoint) -> Unit)? = null,
    chooseLabel: String? = null,
    places: List<PlaceLayer> = emptyList(),
    viewModel: MapViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val modesHere by viewModel.modesHere.collectAsStateWithLifecycle()
    val area by viewModel.area.collectAsStateWithLifecycle()
    var layers by rememberSaveable(stateSaver = layersSaver) {
        mutableStateOf((focus?.mode ?: startMode)?.let(::setOf) ?: TransportMode.entries.toSet())
    }
    var openStop by rememberSaveable(stateSaver = stopRefSaver) { mutableStateOf(null) }
    LaunchedEffect(layers) { viewModel.show(layers) }
    val following = rememberFollowing()
    var placesOn by rememberPlacesOn()
    val choice = PlacesChoice(places.offeredIn(area), placesOn, onChange = { placesOn = it })
    val shownPlaces = choice.load(following.location?.place)

    MapContent(
        state = state,
        layers = layers,
        onChangeLayers = { layers = it },
        modesHere = modesHere,
        onDownload = viewModel::downloadStops,
        modifier = modifier,
        titleRes = if (onChoosePlace != null) R.string.kit_nearby_choose_title else R.string.kit_map,
        onBack = onBack,
        notice = {
            following.Notice()
            shownPlaces.forEach { it.notice() }
        },
        places = choice,
    ) { stops, layersButton ->
        StopsMap(
            stops = stops,
            colours = mapColours(),
            onStopClick = { openStop = it },
            modifier = Modifier.fillMaxSize(),
            focus = remember(stops, focus) { focus?.let { stops.find { stop -> stop.ref == it } } },
            marks = shownPlaces.mapNotNull { it.marks },
            me = following.me,
            onChoosePlace = onChoosePlace,
            chooseLabel = chooseLabel,
            onAreaChange = viewModel::moveTo,
            buttons = {
                layersButton()
                following.Button()
            },
        )
    }
    openStop?.let { stop -> StopSheet(stop, onDismiss = { openStop = null }, onOpenRoute = onOpenRoute) }
    shownPlaces.forEach { it.sheet() }
}

@Composable
fun mapColours() = MapColours(
    modes = TransportMode.entries.associateWith { it.accent },
    // Not the primary colour, which is too similar to that of EMT.
    mixed = ModeAccent(MaterialTheme.colorScheme.inverseSurface, MaterialTheme.colorScheme.inverseOnSurface),
)

/**
 * [map] draws the stops of the [layers], and the button to change them; it is a parameter because the real one
 * cannot run in previews and tests. [notice] goes over it. Only [modesHere] are offered as layers; the others stay
 * as they are, for when the map goes back to where they have stops. With one of the [places] on, there is a map
 * also without stops.
 */
@Composable
internal fun MapContent(
    state: MapUiState,
    layers: Set<TransportMode>,
    onChangeLayers: (Set<TransportMode>) -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    modesHere: List<TransportMode> = TransportMode.entries,
    @StringRes titleRes: Int = R.string.kit_map,
    onBack: (() -> Unit)? = null,
    notice: @Composable () -> Unit = {},
    places: PlacesChoice = PlacesChoice(),
    map: @Composable (stops: List<Stop>, layersButton: @Composable () -> Unit) -> Unit,
) {
    var areLayersOpen by rememberSaveable { mutableStateOf(false) }
    val layersButton = @Composable { LayersButton(onClick = { areLayersOpen = true }) }
    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) ScreenHeader(title = stringResource(titleRes), onBack = onBack)
        if (state is MapUiState.Found || places.on.isNotEmpty()) {
            Column(Modifier.atMostAThird().verticalScroll(rememberScrollState())) {
                if (state is MapUiState.NoStops) NoStopsBanner(state.download, onDownload)
                notice()
            }
            val stops = (state as? MapUiState.Found)?.stops.orEmpty()
            Box(modifier = Modifier.weight(1f)) { map(stops, layersButton) }
        } else {
            Box(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    NoMap(state, onDownload)
                }
                // Other layers can have stops.
                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.small)) { layersButton() }
            }
        }
    }
    if (areLayersOpen) LayersSheet(modesHere, layers, onChangeLayers, places, onDismiss = { areLayersOpen = false })
}

/** What is over the map leaves room for it and for its buttons, also in landscape or with a big text. */
private fun Modifier.atMostAThird() = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(maxHeight = constraints.maxHeight / NOTICES_PART))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Why there is no map. */
@Composable
private fun NoMap(state: MapUiState, onDownload: () -> Unit) {
    when (state) {
        MapUiState.Loading -> LoadingState()
        is MapUiState.NoStops -> NoStops(state.download, onDownload)
        is MapUiState.Found -> Unit
    }
}

@ThemePreviews
@Composable
private fun NoStopsMapPreview() = MapPreview(MapUiState.NoStops(RefreshState.IDLE))

@Composable
private fun MapPreview(state: MapUiState) {
    TransporteMadridTheme {
        Surface {
            MapContent(state, setOf(TransportMode.METRO), onChangeLayers = {}, onDownload = {}, onBack = {}) { _, _ -> }
        }
    }
}
