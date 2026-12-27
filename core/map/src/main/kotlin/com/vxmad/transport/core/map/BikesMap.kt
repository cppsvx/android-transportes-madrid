package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.common.bikes.BikeLevel
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A map with bike [stations], over the city the first time. Each one has the colour of its level, and
 * from near also its number of bikes. The rest is as in [StopsMap].
 */
@Composable
fun BikesMap(
    stations: List<GenericBikeStation>,
    colours: Map<BikeLevel, ModeAccent>,
    onStationClick: (BikeStationRef) -> Unit,
    modifier: Modifier = Modifier,
    me: MyLocation? = null,
    buttons: @Composable () -> Unit = {},
) {
    val state = rememberMapState(start = null, colours) { hasBackground ->
        withBikes(colours, hasFonts = hasBackground)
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
