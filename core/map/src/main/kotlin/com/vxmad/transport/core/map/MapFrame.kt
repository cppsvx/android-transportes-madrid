package com.vxmad.transport.core.map

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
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

/** A map with its style. [map] and [loaded] are null until they are ready. */
internal class MapState(val view: MapView, val map: MapLibreMap?, val loaded: LoadedStyle?, val onRetry: () -> Unit)

/**
 * A map that remembers where the user was. The first time, it is over [start], or over the city.
 *
 * Its background is light or dark, like the theme. [addLayers] adds what goes over it, as in [loadStyle],
 * and it is called again if any of [layerKeys] changes.
 */
@Composable
internal fun rememberMapState(
    start: GeoPoint?,
    vararg layerKeys: Any?,
    addLayers: Style.Builder.(hasBackground: Boolean) -> Style.Builder,
): MapState {
    // From the theme, and not from the phone, in case the app lets choose it one day.
    val background =
        if (MaterialTheme.colorScheme.surface.luminance() < HALF) MapBackground.DARK else MapBackground.LIGHT
    var camera by rememberSaveable { mutableStateOf(start?.let(::cameraOver) ?: madrid) }
    val view = rememberMapView { setUp(camera, background) }
    val map by produceState<MapLibreMap?>(null, view) { view.getMapAsync { value = it } }

    var attempt by remember { mutableIntStateOf(0) }
    val loaded by produceState<LoadedStyle?>(null, map, background, attempt, *layerKeys) {
        value = null
        value = map?.loadStyle(view, background, addLayers)
    }
    DisposableEffect(map) {
        val onIdle = MapLibreMap.OnCameraIdleListener { map?.let { camera = it.cameraPosition } }
        map?.addOnCameraIdleListener(onIdle)
        onDispose { map?.removeOnCameraIdleListener(onIdle) }
    }
    return MapState(view, map, loaded, onRetry = { attempt++ })
}

/**
 * Draws the map of [state] and its credits. [buttons] are in a corner, and [centre] in the middle.
 * [descriptionRes] is what TalkBack reads, and [failureRes] says that there is no background.
 */
@Composable
internal fun MapFrame(
    state: MapState,
    @StringRes descriptionRes: Int,
    @StringRes failureRes: Int,
    modifier: Modifier = Modifier,
    centre: @Composable BoxScope.() -> Unit = {},
    buttons: @Composable () -> Unit = {},
) {
    val description = stringResource(descriptionRes)
    Box(modifier) {
        AndroidView(
            factory = { state.view },
            modifier = Modifier.fillMaxSize(),
            update = { it.contentDescription = description },
        )
        centre()
        // Under the buttons, which have to work on a small map too.
        if (state.loaded?.hasBackground == false) {
            WarningBanner(message = stringResource(failureRes), modifier = Modifier.padding(Spacing.small)) {
                BannerButton(text = stringResource(DesignR.string.designsystem_retry), onClick = state.onRetry)
            }
        }
        Column(Modifier.align(Alignment.BottomEnd), horizontalAlignment = Alignment.End) {
            Column(Modifier.padding(horizontal = Spacing.small), horizontalAlignment = Alignment.End) { buttons() }
            MapCredits(Modifier.padding(Spacing.extraSmall))
        }
    }
}

/**
 * [onTap] receives the place and how far from it a finger reaches, in pixels. It returns whether there was
 * something there.
 */
@Composable
internal fun MapTaps(map: MapLibreMap?, onTap: MapLibreMap.(place: LatLng, reach: Float) -> Boolean) {
    val currentOnTap by rememberUpdatedState(onTap)
    val reach = with(LocalDensity.current) { touchReach.toPx() }
    DisposableEffect(map, reach) {
        val listener = MapLibreMap.OnMapClickListener { place -> map?.currentOnTap(place, reach) == true }
        map?.addOnMapClickListener(listener)
        onDispose { map?.removeOnMapClickListener(listener) }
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

private fun cameraOver(place: GeoPoint): CameraPosition =
    CameraPosition.Builder().target(LatLng(place.latitude, place.longitude)).zoom(FOCUS_ZOOM).build()
