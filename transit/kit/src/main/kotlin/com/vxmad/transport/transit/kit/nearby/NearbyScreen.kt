package com.vxmad.transport.transit.kit.nearby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.NearbyStop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.alerts.AlertCount
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.rememberLocation
import com.vxmad.transport.transit.kit.location.rememberLocationAccess
import com.vxmad.transport.transit.kit.location.solve
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stopDetails
import org.koin.androidx.compose.koinViewModel

/**
 * The stops of each mode that are nearest to the user, or to [place] if there is one. Who does not want
 * to give their location can use [onChooseOnMap].
 */
@Composable
fun NearbyScreen(
    onBack: () -> Unit,
    onOpenStop: (StopRef) -> Unit,
    onChooseOnMap: () -> Unit,
    modifier: Modifier = Modifier,
    place: GeoPoint? = null,
    viewModel: NearbyViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val access = rememberLocationAccess()
    val location = rememberLocation(access.permission, isNeeded = place == null)
    val from = place ?: (location as? LocationState.Found)?.location?.place
    LaunchedEffect(from) { from?.let(viewModel::lookFrom) }

    NearbyContent(
        origin = if (place != null) NearbyOrigin.Chosen else userOrigin(access, location, state),
        state = state,
        actions = NearbyActions(
            onBack = onBack,
            onOpenStop = onOpenStop,
            onChooseOnMap = onChooseOnMap,
            onUseLocation = access.request,
            onSolve = context::solve,
            onDownload = viewModel::downloadStops,
        ),
        modifier = modifier,
    )
}

@Composable
internal fun NearbyContent(
    origin: NearbyOrigin,
    state: NearbyUiState,
    actions: NearbyActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.kit_nearby), onBack = actions.onBack)
        LazyColumn(modifier = Modifier.weight(1f)) {
            when (origin) {
                NearbyOrigin.NotAsked -> item { AskForLocation(actions) }

                NearbyOrigin.Searching -> item { SearchingLocation(actions) }

                is NearbyOrigin.Unknown -> item { NoLocation(origin.problem, actions) }

                NearbyOrigin.Chosen -> nearbyStops(state, actions)

                is NearbyOrigin.User -> {
                    item { ChooseOnMapButton(actions) }
                    if (origin.isApproximate) item { ApproximateLocation(actions) }
                    nearbyStops(state, actions)
                }
            }
        }
    }
}

private fun LazyListScope.nearbyStops(state: NearbyUiState, actions: NearbyActions) {
    when (state) {
        NearbyUiState.Loading -> item { LoadingState() }

        is NearbyUiState.NoStops -> item { NoStops(state.isDownloading, actions.onDownload) }

        is NearbyUiState.Found -> {
            item { StraightLineNote() }
            state.stops.forEach { (mode, stops) ->
                item { SectionHeader(title = stringResource(mode.nameRes)) }
                // Without keys: with them, the list would scroll after a stop that changes its place.
                items(stops) { NearbyStopRow(it, onClick = { actions.onOpenStop(it.stop.ref) }) }
            }
            item { DataAttribution(state.stops.keys) }
        }
    }
}

@Composable
private fun NearbyStopRow(nearby: NearbyStop, onClick: () -> Unit) {
    ListCell(
        title = nearby.stop.name,
        subtitle = stopDetails(nearby.stop),
        leading = { ModeBadge(nearby.stop.mode) },
        trailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlertCount(LocalActiveAlerts.current.about(nearby.stop.ref))
                Text(text = distanceText(nearby.distanceMetres), style = MaterialTheme.typography.bodyMedium)
            }
        },
        onClick = onClick,
    )
}

/** For previews and tests. */
internal fun previewNearby() = NearbyUiState.Found(
    listOf(
        NearbyStop(previewStop(TransportMode.CERCANIAS, "Madrid-Sol"), distanceMetres = 164.0),
        NearbyStop(previewStop(TransportMode.EMT_BUS, "Sevilla", code = "5"), distanceMetres = 87.0),
        NearbyStop(previewStop(TransportMode.EMT_BUS, "Cibeles", code = "72"), distanceMetres = 1234.0),
    ).groupBy { it.stop.mode },
)

@ThemePreviews
@Composable
private fun NearbyPreview() = NearbyPreview(NearbyOrigin.User(isApproximate = true))

@ThemePreviews
@Composable
private fun NotAskedPreview() = NearbyPreview(NearbyOrigin.NotAsked)

@ThemePreviews
@Composable
private fun SearchingPreview() = NearbyPreview(NearbyOrigin.Searching)

@ThemePreviews
@Composable
private fun DeniedPreview() = NearbyPreview(NearbyOrigin.Unknown(LocationProblem.DENIED))

@Composable
private fun NearbyPreview(origin: NearbyOrigin) {
    TransporteMadridTheme {
        Surface { NearbyContent(origin, previewNearby(), NearbyActions({}, {}, {}, {}, {}, {})) }
    }
}
