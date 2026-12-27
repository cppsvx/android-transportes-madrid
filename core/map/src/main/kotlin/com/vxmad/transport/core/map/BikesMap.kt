package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeLevel
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap

/**
 * A map with bike [stations], over [start] the first time, or over the city. Each one has the colour of its level, and
 * from near also its number of bikes. Those of the operators in [rings] have a ring of that colour.
 *
 * If the user chooses an operator, [focus], the map moves to its stations. The rest is as in [StopsMap].
 */
@Composable
fun BikesMap(
    stations: List<GenericBikeStation>,
    colours: Map<BikeLevel, ModeAccent>,
    rings: Map<BikeSystem, Color>,
    onStationClick: (BikeStationRef) -> Unit,
    modifier: Modifier = Modifier,
    start: GeoPoint? = null,
    focus: BikeSystem? = null,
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
    FrameSystem(state.map, focus, stations)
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

/** Shows all the stations of [system] when it changes. Later, the map stays where the user left it. */
@Composable
private fun FrameSystem(map: MapLibreMap?, system: BikeSystem?, stations: List<GenericBikeStation>) {
    var framed by rememberSaveable { mutableStateOf<BikeSystem?>(null) }
    val padding = with(LocalDensity.current) { linePadding.toPx() }
    LaunchedEffect(map, system, stations) {
        if (map == null || system == framed) return@LaunchedEffect
        val places = stations.filter { it.ref.system == system }.map { LatLng(it.place.latitude, it.place.longitude) }
        boundsOf(places)?.let { bounds ->
            withContext(Dispatchers.Main.immediate) { map.moveCamera(map.cameraFor(bounds, padding)) }
        }
        // Without stations yet, it waits for them.
        if (system == null || places.isNotEmpty()) framed = system
    }
}
