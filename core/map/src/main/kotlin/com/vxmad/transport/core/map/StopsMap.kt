package com.vxmad.transport.core.map

import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import com.vxmad.transport.core.designsystem.R as DesignR

/** The centre of the city, from the river to the M-30. */
private val madrid = CameraPosition.Builder().target(LatLng(40.4168, -3.7038)).zoom(12.0).build()

/** Close enough to tell apart the two sides of a street. */
private const val FOCUS_ZOOM = 16.0

private const val MIN_ZOOM = 7.0
private const val MAX_ZOOM = 18.0

/** Half of the smallest touch target: the circles are smaller than a finger. */
private val touchReach = 24.dp

/**
 * A map with [stops], in the colours that [markers] has for each mode. It remembers where the user
 * was; the first time, it is over [focus], which has a ring, or over the city.
 *
 * The stops are visible also without a connection, over a plain background.
 */
@Composable
fun StopsMap(
    stops: List<Stop>,
    markers: Map<TransportMode, ModeAccent>,
    onStopClick: (StopRef) -> Unit,
    modifier: Modifier = Modifier,
    focus: Stop? = null,
) {
    var camera by rememberSaveable { mutableStateOf(focus?.let(::cameraOver) ?: madrid) }
    val mapView = rememberMapView {
        camera(camera)
        minZoomPreference(MIN_ZOOM)
        maxZoomPreference(MAX_ZOOM)
        // The north is always up, and the map flat: turning it by accident only confuses.
        rotateGesturesEnabled(false)
        tiltGesturesEnabled(false)
    }
    val map by produceState<MapLibreMap?>(null, mapView) { mapView.getMapAsync { value = it } }

    val focusColour = MaterialTheme.colorScheme.primary.toArgb()
    var attempt by remember { mutableIntStateOf(0) }
    val loaded by produceState<LoadedStyle?>(null, map, markers, focusColour, attempt) {
        value = null
        value = map?.loadStyle(mapView) { withStops(markers, focusColour) }
    }
    LaunchedEffect(loaded, stops, focus) {
        val style = loaded?.style ?: return@LaunchedEffect
        val features = withContext(Dispatchers.Default) { stops.toFeatures() }
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) { style.showStops(features, listOfNotNull(focus).toFeatures()) }
    }
    MapListeners(map, onStopClick, onCameraIdle = { camera = it })

    val description = stringResource(R.string.map_description)
    Box(modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { it.contentDescription = description },
        )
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
            val stop = map?.stopAt(place, reach)
            if (stop != null) currentOnStopClick(stop)
            stop != null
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
