package com.vxmad.transport.feature.bikes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.designsystem.theme.modeColors
import com.vxmad.transport.core.map.BikeMarks
import com.vxmad.transport.transit.kit.map.PlaceLayer
import com.vxmad.transport.transit.kit.map.PlaceLayerState
import org.koin.androidx.compose.koinViewModel

/** The bike stations over the map of the stops. */
val bikesLayer = PlaceLayer(
    id = "bikes",
    nameRes = R.string.bikes_title,
    iconRes = R.drawable.bikes_ic_bike,
    accent = { MaterialTheme.modeColors.bikes },
    load = { user ->
        val viewModel = koinViewModel<BikesViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        bikesLayerState(state, user, viewModel::toggleFavourite)
    },
)

/** [state] is null while the stations are read. With [user], the open station says how far it is. */
@Composable
internal fun bikesLayerState(
    state: BikesUiState?,
    user: GeoPoint?,
    onToggleFavourite: (BikeStationRef) -> Unit,
): PlaceLayerState {
    var openStation by rememberSaveable(stateSaver = stationRefSaver) { mutableStateOf(null) }
    if (state == null) return PlaceLayerState(marks = null)
    return PlaceLayerState(
        marks = BikeMarks(state.stations, levelAccents(), systemRings(), onClick = { openStation = it }),
        notice = { UnavailableSystems(state.unavailable) },
        sheet = {
            state.stations.find { it.ref == openStation }?.let { found ->
                BikeStationSheet(
                    nearby = found.from(user),
                    updatedAt = state.updatedAt(found),
                    isFavourite = found.ref in state.favourites,
                    onToggleFavourite = { onToggleFavourite(found.ref) },
                    onDismiss = { openStation = null },
                )
            }
        },
    )
}
