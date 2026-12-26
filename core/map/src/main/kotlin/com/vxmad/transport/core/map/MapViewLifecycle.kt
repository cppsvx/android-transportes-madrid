package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView

/** A [MapView] that follows the lifecycle of the screen, and is destroyed when it leaves the composition. */
@Composable
internal fun rememberMapView(options: MapLibreMapOptions.() -> Unit): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember(context) {
        MapLibre.getInstance(context)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).apply(options)).apply { onCreate(null) }
    }
    DisposableEffect(lifecycle, mapView) {
        val observer = MapViewObserver(mapView)
        // It receives at once the events up to the current state.
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            observer.stop()
        }
    }
    DisposableEffect(mapView) {
        onDispose { mapView.onDestroy() }
    }
    return mapView
}

/** The view must not receive an event twice, or leave the screen without the last ones. */
private class MapViewObserver(private val mapView: MapView) : LifecycleEventObserver {
    private var isStarted = false
    private var isResumed = false

    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_START -> {
                mapView.onStart()
                isStarted = true
            }

            Lifecycle.Event.ON_RESUME -> {
                mapView.onResume()
                isResumed = true
            }

            Lifecycle.Event.ON_PAUSE -> pause()

            Lifecycle.Event.ON_STOP -> stop()

            else -> Unit
        }
    }

    fun stop() {
        pause()
        if (isStarted) mapView.onStop()
        isStarted = false
    }

    private fun pause() {
        if (isResumed) mapView.onPause()
        isResumed = false
    }
}
