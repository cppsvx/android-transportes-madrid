package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.vxmad.transport.core.common.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap

/** Enough to see the stops around the user one by one. */
private const val MY_LOCATION_ZOOM = 16.0

/** Takes the map to [place] once, and closer if it is far. Then it calls [onArrive]. */
@Composable
internal fun GoTo(map: MapLibreMap?, place: GeoPoint?, onArrive: () -> Unit) {
    LaunchedEffect(map, place) {
        if (map == null || place == null) return@LaunchedEffect
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) {
            val zoom = maxOf(map.cameraPosition.zoom, MY_LOCATION_ZOOM)
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(place.latitude, place.longitude), zoom))
        }
        onArrive()
    }
}
