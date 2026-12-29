package com.vxmad.transport.feature.city.parking

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.parking.FreeSpacesState
import com.vxmad.transport.core.designsystem.theme.modeColors
import com.vxmad.transport.core.map.CarParkMarks
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.map.PlaceLayer
import com.vxmad.transport.transit.kit.map.PlaceLayerState
import org.koin.androidx.compose.koinViewModel

/** The car parks over the map of the stops. */
val parkingLayer = PlaceLayer(
    id = "parking",
    nameRes = R.string.parking_title,
    iconRes = R.drawable.city_ic_parking,
    accent = { MaterialTheme.modeColors.parking },
    load = { user ->
        val viewModel = koinViewModel<ParkingViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        parkingLayerState(state, user, viewModel::refresh, viewModel::refreshDetails)
    },
)

/** [state] is null while the car parks are read. With [user], the open car park says how far it is. */
@Composable
internal fun parkingLayerState(
    state: ParkingUiState?,
    user: GeoPoint?,
    onRefresh: () -> Unit,
    onRefreshDetails: (id: String) -> Unit,
): PlaceLayerState {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    if (state == null) return PlaceLayerState(marks = null)
    val parking = state.parking
    return PlaceLayerState(
        marks = CarParkMarks(
            carParks = parking.carParks,
            colours = levelAccents(),
            onClick = { id ->
                openId = id
                onRefreshDetails(id)
            },
        ),
        notice = { if (parking.freeSpaces == FreeSpacesState.UNAVAILABLE) NoFreeSpaces(onRefresh) },
        sheet = {
            parking.carParks.find { it.carPark.id == openId }?.let {
                CarParkSheet(it.from(user), onDismiss = { openId = null })
            }
        },
    )
}
