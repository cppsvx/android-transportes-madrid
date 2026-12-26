package com.vxmad.transport.core.map

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.vxmad.transport.core.common.UserLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.location.LocationComponent
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.OnCameraTrackingChangedListener
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style

/** Enough to see the stops around the user one by one. */
private const val FOLLOW_ZOOM = 16.0

/** With less, the map gets closer when it starts to follow the user. */
private const val MIN_FOLLOW_ZOOM = 14.0

private const val FOLLOW_ANIMATION_MILLIS = 750L

/**
 * The user on the map. [location] is null while it is not known. If it [isFollowed], the map moves with
 * the user until they drag it, which calls [onLeave].
 */
class MyLocation(val location: UserLocation?, val isFollowed: Boolean, val onLeave: () -> Unit)

/** Draws [me] over everything else, with a circle as big as the error of the location. */
@Composable
internal fun MyLocationLayer(map: MapLibreMap?, style: Style?, me: MyLocation?) {
    val context = LocalContext.current
    val location = me?.location
    val isFollowed = me?.isFollowed == true
    LaunchedEffect(map, style, location, isFollowed) {
        if (map == null || style == null) return@LaunchedEffect
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) {
            // Another style can be taking the place of this one.
            if (style.isFullyLoaded) map.showMe(context, style, location, isFollowed)
        }
    }

    val currentOnLeave by rememberUpdatedState(me?.onLeave)
    DisposableEffect(map) {
        val listener = object : OnCameraTrackingChangedListener {
            override fun onCameraTrackingDismissed() {
                currentOnLeave?.invoke()
            }

            override fun onCameraTrackingChanged(currentMode: Int) = Unit
        }
        map?.locationComponent?.addOnCameraTrackingChangedListener(listener)
        onDispose { map?.locationComponent?.removeOnCameraTrackingChangedListener(listener) }
    }
}

// The library asks for the permission because it can look for the location, but here it only draws it.
@SuppressLint("MissingPermission")
private fun MapLibreMap.showMe(context: Context, style: Style, location: UserLocation?, isFollowed: Boolean) {
    val component = locationComponent
    if (location == null) {
        if (component.isLocationComponentActivated) component.isLocationComponentEnabled = false
        return
    }
    // Only once: the library adds its layers to the next styles by itself.
    if (!component.isLocationComponentActivated) component.activate(context, style)
    component.isLocationComponentEnabled = true
    component.forceLocationUpdate(location.toAndroid())
    component.follow(isFollowed, cameraPosition.zoom)
}

private fun LocationComponent.activate(context: Context, style: Style) {
    val options = LocationComponentOptions.builder(context)
        // To zoom with two fingers does not stop following the user.
        .trackingGesturesManagement(true)
        .build()
    activateLocationComponent(
        LocationComponentActivationOptions.builder(context, style)
            .locationComponentOptions(options)
            .useDefaultLocationEngine(false)
            .build(),
    )
    // A dot, without the direction where the phone points.
    renderMode = RenderMode.NORMAL
}

private fun LocationComponent.follow(isFollowed: Boolean, zoom: Double) {
    val mode = if (isFollowed) CameraMode.TRACKING else CameraMode.NONE
    if (cameraMode == mode) return
    val newZoom = FOLLOW_ZOOM.takeIf { isFollowed && zoom < MIN_FOLLOW_ZOOM }
    setCameraMode(mode, FOLLOW_ANIMATION_MILLIS, newZoom, null, null, null)
}

private fun UserLocation.toAndroid() = Location("user").also {
    it.latitude = place.latitude
    it.longitude = place.longitude
    accuracyMetres?.let(it::setAccuracy)
    it.time = System.currentTimeMillis()
    it.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
}
