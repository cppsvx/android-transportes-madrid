package com.vxmad.transport.core.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toColorInt
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import com.vxmad.transport.core.designsystem.R as DesignR

/** The centre of the city, from the river to the M-30. */
private val madrid = CameraPosition.Builder().target(LatLng(40.4168, -3.7038)).zoom(12.0).build()

/** Close enough to tell apart the two sides of a street. */
private const val FOCUS_ZOOM = 16.0

private const val MIN_ZOOM = 7.0
internal const val MAX_ZOOM = 18.0

/** A surface with less light than this is dark. */
private const val HALF = 0.5f

/** Half of the smallest touch target: the circles are smaller than a finger. */
private val touchReach = 24.dp

/**
 * A map with [stops]. The ones that are close together are a circle with their number, and a tap on it
 * zooms in. It remembers where the user was; the first time, it is over [focus], which has a ring, or
 * over the city.
 *
 * With [line], the stops are those of a line, in order. They are drawn over its paths and not in groups,
 * and the first time the map shows the whole line. A button does it again.
 *
 * With [me], it shows where the user is. [buttons] are in a corner, over the map.
 * With [onChoosePlace], the user can choose the centre of the map with a button, whose text is [chooseLabel].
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
    me: MyLocation? = null,
    onChoosePlace: ((GeoPoint) -> Unit)? = null,
    chooseLabel: String? = null,
    buttons: @Composable () -> Unit = {},
) {
    // From the theme, and not from the phone, in case the app lets choose it one day.
    val background =
        if (MaterialTheme.colorScheme.surface.luminance() < HALF) MapBackground.DARK else MapBackground.LIGHT
    val isLine = line != null
    var camera by rememberSaveable { mutableStateOf(focus?.let(::cameraOver) ?: madrid) }
    val mapView = rememberMapView { setUp(camera, background) }
    val map by produceState<MapLibreMap?>(null, mapView) { mapView.getMapAsync { value = it } }

    val bounds = remember(stops, line) { line?.boundsWith(stops) }
    FrameLineOnce(map, bounds)

    var attempt by remember { mutableIntStateOf(0) }
    val loaded by produceState<LoadedStyle?>(null, map, background, colours, isLine, attempt) {
        value = null
        val icons = stopIcons(mapView.context, colours)
        value = map?.loadStyle(mapView, background) { hasBackground ->
            // Before the stops, which go over them.
            withPaths(colours).withStops(colours, icons, hasFonts = hasBackground, areGrouped = !isLine)
        }
    }
    LaunchedEffect(loaded, stops, focus, line) {
        val style = loaded?.style ?: return@LaunchedEffect
        val features = withContext(Dispatchers.Default) { stops.toFeatures() }
        val paths = withContext(Dispatchers.Default) { line?.toFeatures() }
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) {
            style.showStops(features, listOfNotNull(focus).toFeatures())
            paths?.let(style::showPaths)
        }
    }
    MyLocationLayer(map, loaded?.style, me)
    MapListeners(map, onStopClick, onCameraIdle = { camera = it })

    val description = stringResource(R.string.map_description)
    Box(modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { it.contentDescription = description },
        )
        if (onChoosePlace != null) CentreCross(Modifier.align(Alignment.Center))
        Column(Modifier.align(Alignment.BottomEnd), horizontalAlignment = Alignment.End) {
            Column(Modifier.padding(horizontal = Spacing.small), horizontalAlignment = Alignment.End) {
                buttons()
                if (bounds != null) FitLineButton(map, bounds)
                if (onChoosePlace != null) ChoosePlaceButton(map, chooseLabel, onChoosePlace)
            }
            MapCredits(Modifier.padding(Spacing.extraSmall))
        }
        if (loaded?.hasBackground == false) {
            WarningBanner(
                message = stringResource(R.string.map_background_failed),
                modifier = Modifier.padding(Spacing.small),
            ) {
                BannerButton(text = stringResource(DesignR.string.designsystem_retry), onClick = { attempt++ })
            }
        }
    }
}

private fun MapLibreMapOptions.setUp(camera: CameraPosition, background: MapBackground) {
    camera(camera)
    minZoomPreference(MIN_ZOOM)
    maxZoomPreference(MAX_ZOOM)
    // The north is always up, and the map flat: turning it by accident only confuses.
    rotateGesturesEnabled(false)
    tiltGesturesEnabled(false)
    foregroundLoadColor(background.colour.toColorInt())
    // MapCredits says it better: always visible, and in the language of the user.
    attributionEnabled(false)
    logoEnabled(false)
}

@Composable
private fun MapListeners(
    map: MapLibreMap?,
    onStopClick: (StopRef) -> Unit,
    onCameraIdle: (CameraPosition) -> Unit,
) {
    val currentOnStopClick by rememberUpdatedState(onStopClick)
    val currentOnCameraIdle by rememberUpdatedState(onCameraIdle)
    val reach = with(LocalDensity.current) { touchReach.toPx() }
    DisposableEffect(map, reach) {
        val onClick = MapLibreMap.OnMapClickListener { place ->
            val tapped = map?.tappedAt(place, reach)
            when (tapped) {
                is Tapped.OneStop -> currentOnStopClick(tapped.stop)
                is Tapped.Cluster -> map.open(tapped)
                null -> Unit
            }
            tapped != null
        }
        val onIdle = MapLibreMap.OnCameraIdleListener { map?.let { currentOnCameraIdle(it.cameraPosition) } }
        map?.addOnMapClickListener(onClick)
        map?.addOnCameraIdleListener(onIdle)
        onDispose {
            map?.removeOnMapClickListener(onClick)
            map?.removeOnCameraIdleListener(onIdle)
        }
    }
}

private fun cameraOver(stop: Stop): CameraPosition =
    CameraPosition.Builder().target(LatLng(stop.latitude, stop.longitude)).zoom(FOCUS_ZOOM).build()
