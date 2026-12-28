package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeLevel
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A map with bike [stations], over [start] the first time, or over the city. Each one has the colour of its level, and
 * from near also its number of bikes. Those of the operators in [rings] have a ring of that colour.
 *
 * The rest is as in [StopsMap].
 */
@Composable
fun BikesMap(
    stations: List<GenericBikeStation>,
    colours: Map<BikeLevel, ModeAccent>,
    rings: Map<BikeSystem, Color>,
    onStationClick: (BikeStationRef) -> Unit,
    modifier: Modifier = Modifier,
    start: GeoPoint? = null,
    me: MyLocation? = null,
    buttons: @Composable () -> Unit = {},
) {
    val state = rememberMapState(start, colours, rings) { hasBackground ->
        withBikes(colours, rings, hasFonts = hasBackground)
    }
    LaunchedEffect(state.loaded, stations) {
        val style = state.loaded?.style ?: return@LaunchedEffect
        val features = withContext(Dispatchers.Default) { stations.toBikeFeatures() }
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) { style.showBikes(features) }
    }
    MyLocationLayer(state.map, state.loaded?.style, me)
    MapTaps(state.map) { place, reach ->
        val station = nearestFeature(place, reach, BIKES)
        station?.let { onStationClick(it.toBikeStationRef()) }
        station != null
    }
    MapFrame(
        state = state,
        descriptionRes = R.string.map_bikes_description,
        failureRes = R.string.map_bikes_background_failed,
        modifier = modifier,
        buttons = buttons,
    )
}
