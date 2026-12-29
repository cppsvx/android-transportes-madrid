package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.vxmad.transport.core.common.GeoArea
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A map with [stops]. The ones that are close together are a circle with their number, and a tap on it
 * zooms in. It remembers where the user was; the first time, it is over [focus], which has a ring, or
 * over the city.
 *
 * With [line], the stops are those of a line, in order. They are drawn over its paths and not in groups,
 * and the first time the map shows the whole line. A button does it again.
 *
 * The [marks] are over the stops, and a tap opens the nearest thing of all.
 * With [me], it shows where the user is. [buttons] are in a corner, over the map.
 * With [onChoosePlace], the user can choose the centre of the map with a button, whose text is [chooseLabel].
 * [onAreaChange] receives what is on the screen each time that the map stops moving.
 *
 * The stops are visible also without a connection, over a plain background. The background is light or
 * dark, like the theme.
 */
@Composable
fun StopsMap(
    stops: List<Stop>,
    colours: MapColours,
    onStopClick: (StopRef) -> Unit,
    modifier: Modifier = Modifier,
    focus: Stop? = null,
    line: LinePaths? = null,
    marks: List<MapMarks> = emptyList(),
    me: MyLocation? = null,
    onChoosePlace: ((GeoPoint) -> Unit)? = null,
    chooseLabel: String? = null,
    onAreaChange: (GeoArea) -> Unit = {},
    buttons: @Composable () -> Unit = {},
) {
    val isLine = line != null
    val context = LocalContext.current
    val state = rememberMapState(focus?.place, colours, isLine) { hasBackground ->
        // Before the stops, which go over them.
        withPaths()
            .withStops(colours, stopIcons(context, colours), hasFonts = hasBackground, areGrouped = !isLine)
    }
    val map = state.map

    val bounds = remember(stops, line) { line?.boundsWith(stops) }
    FrameLineOnce(map, bounds)
    LaunchedEffect(state.loaded, stops, focus, line) {
        val style = state.loaded?.style ?: return@LaunchedEffect
        val features = withContext(Dispatchers.Default) { stops.toFeatures() }
        val paths = withContext(Dispatchers.Default) { line?.toFeatures() }
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) {
            style.showStops(features, listOfNotNull(focus).toFeatures())
            if (line != null && paths != null) style.showPaths(paths, line.accent)
        }
    }
    MarksLayers(state.loaded, marks)
    MyLocationLayer(map, state.loaded?.style, me)
    VisibleArea(map, state.loaded?.style, onAreaChange)
    MapTaps(map) { place, reach ->
        val tapped = tappedAt(place, reach, marks)
        when (tapped) {
            is Tapped.OneStop -> onStopClick(tapped.stop)
            is Tapped.Cluster -> open(tapped)
            is Tapped.Bike -> marks.filterIsInstance<BikeMarks>().forEach { it.onClick(tapped.station) }
            is Tapped.CarPark -> marks.filterIsInstance<CarParkMarks>().forEach { it.onClick(tapped.id) }
            null -> Unit
        }
        tapped != null
    }

    MapFrame(
        state = state,
        descriptionRes = R.string.map_description,
        failureRes = R.string.map_background_failed,
        modifier = modifier,
        centre = { if (onChoosePlace != null) CentreCross(Modifier.align(Alignment.Center)) },
    ) {
        buttons()
        if (bounds != null) FitLineButton(map, bounds)
        if (onChoosePlace != null) ChoosePlaceButton(map, chooseLabel, onChoosePlace)
    }
}
