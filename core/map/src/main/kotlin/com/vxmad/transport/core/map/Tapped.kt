package com.vxmad.transport.core.map

import android.graphics.PointF
import android.graphics.RectF
import com.vxmad.transport.core.common.StopRef
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point
import kotlin.math.hypot

/** What the user has tapped. */
internal sealed interface Tapped {
    data class OneStop(val stop: StopRef) : Tapped
    data class Cluster(val feature: Feature, val place: LatLng) : Tapped
}

/** The stop or cluster that is nearest to [place], and not further than [reach] pixels. */
internal fun MapLibreMap.tappedAt(place: LatLng, reach: Float): Tapped? {
    val nearest = nearestFeature(place, reach, STOPS, STOP_ICONS, CLUSTERS) ?: return null
    val stop = nearest.toStopRef()
    val point = nearest.geometry() as? Point
    return when {
        stop != null -> Tapped.OneStop(stop)
        point != null -> Tapped.Cluster(nearest, LatLng(point.latitude(), point.longitude()))
        else -> null
    }
}

/** The feature of [layers] that is nearest to [place], and not further than [reach] pixels. */
internal fun MapLibreMap.nearestFeature(place: LatLng, reach: Float, vararg layers: String): Feature? {
    val touch = projection.toScreenLocation(place)
    val area = RectF(touch.x - reach, touch.y - reach, touch.x + reach, touch.y + reach)
    return queryRenderedFeatures(area, *layers).minByOrNull { distance(it, touch) }
}

/** Moves the camera to where the cluster breaks into smaller ones, or into its stops. */
internal fun MapLibreMap.open(cluster: Tapped.Cluster) {
    val source = style?.getSourceAs<GeoJsonSource>(STOPS) ?: return
    val zoom = source.getClusterExpansionZoom(cluster.feature).toDouble()
    animateCamera(CameraUpdateFactory.newLatLngZoom(cluster.place, zoom))
}

private fun MapLibreMap.distance(feature: Feature, touch: PointF): Float {
    val point = feature.geometry() as? Point ?: return Float.MAX_VALUE
    val centre = projection.toScreenLocation(LatLng(point.latitude(), point.longitude()))
    return hypot(centre.x - touch.x, centre.y - touch.y)
}
