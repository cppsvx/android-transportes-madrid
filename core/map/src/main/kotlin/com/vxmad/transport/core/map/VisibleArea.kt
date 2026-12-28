package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.vxmad.transport.core.common.GeoArea
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style

/** Calls [onChange] with what is on the screen, when the map is ready and each time that it stops moving. */
@Composable
internal fun VisibleArea(map: MapLibreMap?, style: Style?, onChange: (GeoArea) -> Unit) {
    val currentOnChange by rememberUpdatedState(onChange)
    DisposableEffect(map, style) {
        if (map == null || style == null) return@DisposableEffect onDispose {}
        val listener = MapLibreMap.OnCameraIdleListener { currentOnChange(map.visibleArea()) }
        listener.onCameraIdle()
        map.addOnCameraIdleListener(listener)
        onDispose { map.removeOnCameraIdleListener(listener) }
    }
}

private fun MapLibreMap.visibleArea(): GeoArea = with(projection.visibleRegion.latLngBounds) {
    GeoArea(south = latitudeSouth, west = longitudeWest, north = latitudeNorth, east = longitudeEast)
}
