package com.vxmad.transport.core.map

import android.graphics.Color
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import kotlin.math.hypot

private const val STOPS = "stops"
private const val FOCUS = "focus"

/** The circles grow between these two: from the whole city to a few streets. */
private const val FAR_ZOOM = 10
private const val NEAR_ZOOM = 16

private const val FOCUS_RING_WIDTH = 4f

/** Adds the layers of the stops, which are empty until [showStops]. */
internal fun Style.Builder.withStops(markers: Map<TransportMode, ModeAccent>, focusColour: Int): Style.Builder =
    withSource(GeoJsonSource(STOPS))
        .withSource(GeoJsonSource(FOCUS))
        .withLayer(focusLayer(focusColour))
        .withLayer(stopLayer(markers))

/** [focus] has a ring around it. Does nothing if another style is taking the place of this one. */
internal fun Style.showStops(stops: FeatureCollection, focus: FeatureCollection) {
    if (!isFullyLoaded) return
    getSourceAs<GeoJsonSource>(STOPS)?.setGeoJson(stops)
    getSourceAs<GeoJsonSource>(FOCUS)?.setGeoJson(focus)
}

/** The stop that is nearest to [place], and not further than [reach] pixels. */
internal fun MapLibreMap.stopAt(place: LatLng, reach: Float): StopRef? {
    val touch = projection.toScreenLocation(place)
    val area = RectF(touch.x - reach, touch.y - reach, touch.x + reach, touch.y + reach)
    return queryRenderedFeatures(area, STOPS)
        .minByOrNull { feature -> (feature.geometry() as? Point)?.let { distance(it, touch) } ?: Float.MAX_VALUE }
        ?.toStopRef()
}

private fun MapLibreMap.distance(point: Point, touch: PointF): Float {
    val centre = projection.toScreenLocation(LatLng(point.latitude(), point.longitude()))
    return hypot(centre.x - touch.x, centre.y - touch.y)
}

private fun stopLayer(markers: Map<TransportMode, ModeAccent>) = CircleLayer(STOPS, STOPS).withProperties(
    circleColor(byMode(markers) { it.container.toArgb() }),
    // It separates the stops that are together, and gives a shape to Metro, which is white.
    circleStrokeColor(byMode(markers) { it.content.toArgb() }),
    circleStrokeWidth(1f),
    circleRadius(byZoom(far = 3f, near = 9f)),
)

private fun focusLayer(colour: Int) = CircleLayer(FOCUS, FOCUS).withProperties(
    circleColor(Color.TRANSPARENT),
    circleStrokeColor(colour),
    circleStrokeWidth(FOCUS_RING_WIDTH),
    circleRadius(byZoom(far = 6f, near = 13f)),
)

private fun byMode(markers: Map<TransportMode, ModeAccent>, colour: (ModeAccent) -> Int): Expression =
    Expression.match(
        Expression.get(MODE_PROPERTY),
        Expression.color(Color.GRAY),
        *markers.map { (mode, accent) -> Expression.stop(mode.name, Expression.color(colour(accent))) }.toTypedArray(),
    )

private fun byZoom(far: Float, near: Float): Expression = Expression.interpolate(
    Expression.linear(),
    Expression.zoom(),
    Expression.stop(FAR_ZOOM, far),
    Expression.stop(NEAR_ZOOM, near),
)
