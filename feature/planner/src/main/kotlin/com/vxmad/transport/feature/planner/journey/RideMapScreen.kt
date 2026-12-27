package com.vxmad.transport.feature.planner.journey

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.LinePaths
import com.vxmad.transport.core.map.StopsMap
import com.vxmad.transport.feature.planner.PlannerViewModel
import com.vxmad.transport.feature.planner.previewItineraries
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.displayName
import com.vxmad.transport.transit.kit.map.mapColours
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import com.vxmad.transport.transit.kit.R as KitR

/** The way of a ride and its stops. [journey] and [leg] are the positions of its journey and of itself. */
@Composable
fun RideMapScreen(
    journey: Int,
    leg: Int,
    navigation: JourneyNavigation,
    planner: PlannerViewModel,
    modifier: Modifier = Modifier,
) {
    val itinerary = rememberJourney(planner, journey, navigation.onMissing)
    val ride = itinerary?.legs?.getOrNull(leg) as? ItineraryLeg.Ride ?: return
    val viewModel = koinViewModel<RideMapViewModel> { parametersOf(ride) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    RideMapContent(ride, state, navigation.onBack, modifier) { path ->
        StopsMap(
            stops = remember(ride) { ride.calls.map { it.stop } },
            colours = mapColours(),
            onStopClick = navigation.onOpenStop,
            modifier = Modifier.fillMaxSize(),
            line = remember(path) { LinePaths(ride.route.mode, listOfNotNull(path)) },
        )
    }
}

/** [map] draws the ride; it is a parameter because the real one cannot run in previews and tests. */
@Composable
internal fun RideMapContent(
    ride: ItineraryLeg.Ride,
    state: RideMapUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    map: @Composable (path: List<GeoPoint>?) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(KitR.string.kit_line, ride.route.displayName), onBack = onBack)
        when (state) {
            RideMapUiState.Loading -> LoadingState()

            is RideMapUiState.Found -> {
                if (state.path == null) WarningBanner(message = stringResource(KitR.string.kit_map_no_path))
                Box(modifier = Modifier.weight(1f)) { map(state.path) }
                DataAttribution(listOf(ride.route.mode))
            }
        }
    }
}

@ThemePreviews
@Composable
private fun RideMapPreview() {
    TransporteMadridTheme {
        Surface { RideMapContent(previewItineraries().first().rides.first(), RideMapUiState.Found(null), {}) {} }
    }
}
