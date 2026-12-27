package com.vxmad.transport.feature.city.parking

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.parking.CarParkNow
import com.vxmad.transport.core.common.parking.FreeSpacesState
import com.vxmad.transport.core.common.parking.Parking
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.RefreshableContent
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.CarParksMap
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.AttributionLinks
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.formatDate
import com.vxmad.transport.transit.kit.location.ListOrigin
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.NearestFirst
import com.vxmad.transport.transit.kit.location.solve
import com.vxmad.transport.transit.kit.map.rememberFollowing
import org.koin.androidx.compose.koinViewModel
import com.vxmad.transport.core.designsystem.R as DesignR
import com.vxmad.transport.transit.kit.R as KitR

/** The page of the city council about this data. */
private const val SOURCE_URL = "https://datos.madrid.es/dataset/50027-0-aparcamientosocupacionyservicios"

/** The two ways to see the car parks. */
internal enum class ParkingView(@param:StringRes val labelRes: Int) {
    MAP(R.string.parking_view_map),
    LIST(R.string.parking_view_list),
}

/**
 * The public car parks of the city with their prices, and the free spaces of those that say them, on a map or
 * in a list by district. With the location of the user, the nearest ones go first in the list.
 */
@Composable
fun ParkingScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: ParkingViewModel = koinViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var view by rememberSaveable { mutableStateOf(ParkingView.MAP) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val following = rememberFollowing()
    val place = following.location?.place
    val openCarPark = { id: String ->
        openId = id
        viewModel.refreshDetails(id)
    }

    ParkingContent(
        state = state,
        view = view,
        origin = ListOrigin(place, following.problem, canAsk = !following.access.permission.isGranted),
        actions = ParkingActions(
            onBack = onBack,
            onRefresh = viewModel::refresh,
            onSelectView = { view = it },
            onOpenCarPark = openCarPark,
            onUseLocation = following.access.request,
            onSolve = context::solve,
        ),
        modifier = modifier,
        notice = { following.Notice() },
    ) { carParks ->
        CarParksMap(
            carParks = carParks,
            colours = levelAccents(),
            onCarParkClick = openCarPark,
            modifier = Modifier.fillMaxSize(),
            me = following.me,
            buttons = { following.Button() },
        )
    }
    state?.parking?.carParks?.find { it.carPark.id == openId }?.let {
        CarParkSheet(it.from(place), onDismiss = { openId = null })
    }
}

/** What the user can do with the car parks. */
internal class ParkingActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onSelectView: (ParkingView) -> Unit = {},
    val onOpenCarPark: (id: String) -> Unit = {},
    val onUseLocation: () -> Unit = {},
    val onSolve: (LocationProblem) -> Unit = {},
)

/**
 * [map] draws the car parks; it is a parameter because the real one cannot run in previews and tests.
 * [notice] goes over it.
 */
@Composable
internal fun ParkingContent(
    state: ParkingUiState?,
    view: ParkingView,
    origin: ListOrigin,
    actions: ParkingActions,
    modifier: Modifier = Modifier,
    notice: @Composable () -> Unit = {},
    map: @Composable (List<CarParkNow>) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.parking_title), onBack = actions.onBack) {
            IconButton(onClick = actions.onRefresh) {
                Icon(painterResource(KitR.drawable.kit_ic_refresh), stringResource(R.string.parking_refresh))
            }
        }
        ChipRow(
            labels = ParkingView.entries.map { stringResource(it.labelRes) },
            selectedIndex = view.ordinal,
            onChipClick = { actions.onSelectView(ParkingView.entries[it]) },
        )
        if (state == null) {
            LoadingState()
            return@Column
        }
        if (state.parking.freeSpaces == FreeSpacesState.UNAVAILABLE) NoFreeSpaces(actions.onRefresh)
        when (view) {
            ParkingView.MAP -> {
                notice()
                Box(Modifier.weight(1f)) { map(state.parking.carParks) }
                ParkingLegend()
                ParkingAttribution()
            }

            ParkingView.LIST ->
                RefreshableContent(state.isRefreshing, actions.onRefresh, Modifier.weight(1f)) {
                    CarParksList(state.parking, origin, actions)
                }
        }
    }
}

@Composable
private fun NoFreeSpaces(onRetry: () -> Unit) {
    WarningBanner(
        message = stringResource(R.string.parking_free_unavailable),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    ) {
        BannerButton(stringResource(DesignR.string.designsystem_retry), onRetry)
    }
}

@Composable
private fun CarParksList(parking: Parking, origin: ListOrigin, actions: ParkingActions) {
    val districts = remember(parking.carParks, origin.place) { parking.carParks.byDistrict(origin.place) }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                text = stringResource(R.string.parking_rates_from, formatDate(parking.ratesFrom)),
                modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item {
            NearestFirst(
                askText = stringResource(R.string.parking_nearest_first),
                origin = origin,
                onAsk = actions.onUseLocation,
                onSolve = actions.onSolve,
            )
        }
        districts.forEach { (district, carParks) ->
            item { SectionHeader(district) }
            // Without keys: with them, the list would scroll after a car park that changes its place.
            items(carParks) { CarParkRow(it, onClick = { actions.onOpenCarPark(it.now.carPark.id) }) }
        }
        item { ParkingAttribution() }
    }
}

/** Credits the city council, as [com.vxmad.transport.transit.kit.DataAttribution]. */
@Composable
fun ParkingAttribution() {
    AttributionLinks(listOf(stringResource(R.string.parking_attribution) to SOURCE_URL))
}

@ThemePreviews
@Composable
private fun ParkingPreview() {
    TransporteMadridTheme {
        Surface {
            ParkingContent(ParkingUiState(previewParking()), ParkingView.LIST, ListOrigin(), ParkingActions()) {}
        }
    }
}
