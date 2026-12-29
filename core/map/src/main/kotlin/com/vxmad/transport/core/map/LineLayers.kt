package com.vxmad.transport.core.map

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.toArgb
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.simplifiedForZoom
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val PATHS = "paths"
private const val PATH_OUTLINES = "path-outlines"

/** In dp, from far and from near. */
private const val FAR_WIDTH = 3f
private const val NEAR_WIDTH = 7f

/** On both sides together. */
private const val OUTLINE_WIDTH = 2f

/** The ways that a line follows on the map, which are drawn with [accent], the one of its badge. */
@Immutable
data class LinePaths(val accent: ModeAccent, val paths: List<List<GeoPoint>>)

/** Adds the layers of the paths, which are empty until [showPaths]. */
internal fun Style.Builder.withPaths(): Style.Builder {
    withSource(GeoJsonSource(PATHS))
    // It gives a shape to the light colours, such as the white of the line R of Metro. It is a layer
    // under the other one, so that it does not cut the paths where they cross.
    withLayer(pathLayer(PATH_OUTLINES, extraWidth = OUTLINE_WIDTH))
    return withLayer(pathLayer(PATHS, extraWidth = 0f))
}

/** Does nothing if another style is taking the place of this one. */
internal fun Style.showPaths(paths: FeatureCollection, accent: ModeAccent) {
    if (!isFullyLoaded) return
    getLayer(PATH_OUTLINES)?.setProperties(lineColor(accent.content.toArgb()))
    getLayer(PATHS)?.setProperties(lineColor(accent.container.toArgb()))
    getSourceAs<GeoJsonSource>(PATHS)?.setGeoJson(paths)
}

/**
 * The paths as the map library wants them, without the points that cannot be noticed from the nearest
 * zoom. For the zooms that are further away, the library leaves out more by itself.
 */
internal fun LinePaths.toFeatures(): FeatureCollection = FeatureCollection.fromFeatures(
    // One point is not a line.
    paths.filter { it.size > 1 }.map { path ->
        val points = path.simplifiedForZoom(MAX_ZOOM).map { Point.fromLngLat(it.longitude, it.latitude) }
        Feature.fromGeometry(LineString.fromLngLats(points))
    },
)

/** Its colour comes with the paths, in [showPaths]. */
private fun pathLayer(id: String, extraWidth: Float) = LineLayer(id, PATHS).withProperties(
    lineWidth(byZoom(far = FAR_WIDTH + extraWidth, near = NEAR_WIDTH + extraWidth)),
    lineCap(Property.LINE_CAP_ROUND),
    lineJoin(Property.LINE_JOIN_ROUND),
)
