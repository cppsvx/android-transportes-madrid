package com.vxmad.transport.core.map

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.toArgb
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleSortKey
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.symbolSortKey
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection

/** The source of all the stops, and the layer of their circles, which only a map without clusters has. */
internal const val STOPS = "stops"

/** The layer of the icons of the stops that are on their own. */
internal const val STOP_ICONS = "stop-icons"
internal const val CLUSTERS = "clusters"
private const val CLUSTER_COUNTS = "cluster-counts"

/** The highest layer of the stops. */
internal const val FOCUS = "focus"

/** The library adds these to each cluster. */
private const val COUNT = "point_count"
private const val SHORT_COUNT = "point_count_abbreviated"

/** The first and the last mode of a cluster. If they are the same, all its stops are of that mode. */
private const val FIRST_MODE = "firstMode"
private const val LAST_MODE = "lastMode"

/** From the next zoom on, every stop is on its own: there are only a few on the screen. */
private const val MAX_CLUSTER_ZOOM = 13

/** How near two stops have to be to go together, in dp. */
private const val CLUSTER_RADIUS = 50

/** The clusters grow at these numbers of stops. */
private const val MANY_STOPS = 25
private const val LOTS_OF_STOPS = 250

private const val SMALL_CLUSTER = 14f
private const val MEDIUM_CLUSTER = 18f
private const val LARGE_CLUSTER = 23f

/** The font of the background map, which is the only one that its server has for sure. */
internal const val COUNT_FONT = "Noto Sans Regular"
private const val COUNT_SIZE = 13f

/** The circles grow between these two: from the whole city to a few streets. */
private const val FAR_ZOOM = 10
private const val NEAR_ZOOM = 16

/** Without clusters, the stops have an icon from this zoom on. Before, they are too close together for it. */
private const val ICON_ZOOM = 14
private const val FAR_ICON = 0.5f
private const val MEDIUM_ICON = 0.75f

private const val FOCUS_RING_WIDTH = 4f

/** [mixed] is for the groups with stops of several modes, and for the ring of a stop. */
@Immutable
data class MapColours(val modes: Map<TransportMode, ModeAccent>, val mixed: ModeAccent)

/**
 * Adds the layers of the stops, which are empty until [showStops]. [icons] are those of [stopIcons].
 *
 * Without [hasFonts] the clusters have no number. If the style asked for a font that it cannot load, the
 * library would not draw the circles either.
 *
 * With [areGrouped], the clusters leave room for the icon of a stop at any zoom. Without it there are no
 * clusters, and every stop is visible from any zoom: as a circle, and as an icon when the map is near.
 */
internal fun Style.Builder.withStops(
    colours: MapColours,
    icons: Map<String, Bitmap>,
    hasFonts: Boolean,
    areGrouped: Boolean,
): Style.Builder {
    icons.forEach { (name, icon) -> withImage(name, icon) }
    withSource(GeoJsonSource(STOPS, if (areGrouped) clusterOptions() else GeoJsonOptions()))
    withSource(GeoJsonSource(FOCUS))
    if (!areGrouped) withLayer(stopLayer(colours))
    withLayer(stopIconLayer().apply { if (!areGrouped) minZoom = ICON_ZOOM.toFloat() })
    withLayer(clusterLayer(colours))
    if (hasFonts) withLayer(clusterCountLayer(colours))
    return withLayer(focusLayer(colours.mixed.container.toArgb()))
}

/** [focus] has a ring around it. Does nothing if another style is taking the place of this one. */
internal fun Style.showStops(stops: FeatureCollection, focus: FeatureCollection) {
    if (!isFullyLoaded) return
    getSourceAs<GeoJsonSource>(STOPS)?.setGeoJson(stops)
    getSourceAs<GeoJsonSource>(FOCUS)?.setGeoJson(focus)
}

private fun clusterOptions(): GeoJsonOptions {
    val mode = Expression.get(MODE_PROPERTY)
    val first = Expression.min(Expression.accumulated(), Expression.get(FIRST_MODE))
    val last = Expression.max(Expression.accumulated(), Expression.get(LAST_MODE))
    return GeoJsonOptions()
        .withCluster(true)
        .withClusterMaxZoom(MAX_CLUSTER_ZOOM)
        .withClusterRadius(CLUSTER_RADIUS)
        .withClusterProperty(FIRST_MODE, first, mode)
        .withClusterProperty(LAST_MODE, last, mode)
}

private fun stopLayer(colours: MapColours): CircleLayer {
    val mode = Expression.get(MODE_PROPERTY)
    return CircleLayer(STOPS, STOPS)
        .withFilter(Expression.not(Expression.has(COUNT)))
        .withProperties(
            circleColor(byMode(mode, colours) { it.container.toArgb() }),
            // It separates the stops that are together, and gives a shape to Metro, which is white.
            circleStrokeColor(byMode(mode, colours) { it.content.toArgb() }),
            circleStrokeWidth(1f),
            circleRadius(byZoom(far = 3f, near = 9f)),
            // The first modes have fewer stops, so they go over the others.
            circleSortKey(Expression.product(Expression.literal(-1), mode)),
        )
        .apply { maxZoom = ICON_ZOOM.toFloat() }
}

private fun stopIconLayer(): SymbolLayer {
    val mode = Expression.get(MODE_PROPERTY)
    return SymbolLayer(STOP_ICONS, STOPS)
        .withFilter(Expression.not(Expression.has(COUNT)))
        .withProperties(
            iconImage(Expression.concat(Expression.literal(STOP_ICON_PREFIX), Expression.toString(mode))),
            iconSize(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(FAR_ZOOM, FAR_ICON),
                    Expression.stop(ICON_ZOOM, MEDIUM_ICON),
                    Expression.stop(NEAR_ZOOM, 1f),
                ),
            ),
            // Every stop is visible, and none hides the names of the streets.
            iconAllowOverlap(true),
            iconIgnorePlacement(true),
            // The same order as in the circles.
            symbolSortKey(Expression.product(Expression.literal(-1), mode)),
        )
}

private fun clusterLayer(colours: MapColours) = CircleLayer(CLUSTERS, STOPS)
    .withFilter(Expression.has(COUNT))
    .withProperties(
        circleColor(ofCluster(colours) { it.container.toArgb() }),
        circleStrokeColor(ofCluster(colours) { it.content.toArgb() }),
        circleStrokeWidth(1f),
        circleRadius(
            Expression.step(
                Expression.get(COUNT),
                Expression.literal(SMALL_CLUSTER),
                Expression.stop(MANY_STOPS, MEDIUM_CLUSTER),
                Expression.stop(LOTS_OF_STOPS, LARGE_CLUSTER),
            ),
        ),
    )

private fun clusterCountLayer(colours: MapColours) = SymbolLayer(CLUSTER_COUNTS, STOPS)
    .withFilter(Expression.has(COUNT))
    .withProperties(
        textField(Expression.toString(Expression.get(SHORT_COUNT))),
        textFont(arrayOf(COUNT_FONT)),
        textSize(COUNT_SIZE),
        textColor(ofCluster(colours) { it.content.toArgb() }),
        // The number belongs to its circle: it must not hide, nor hide the names of the streets.
        textAllowOverlap(true),
        textIgnorePlacement(true),
    )

private fun focusLayer(colour: Int) = CircleLayer(FOCUS, FOCUS).withProperties(
    circleColor(Color.TRANSPARENT),
    circleStrokeColor(colour),
    circleStrokeWidth(FOCUS_RING_WIDTH),
    circleRadius(byZoom(far = 6f, near = 13f)),
)

/** The colour of the mode of its stops, if all are of the same one. */
private fun ofCluster(colours: MapColours, colour: (ModeAccent) -> Int): Expression {
    val first = Expression.get(FIRST_MODE)
    return Expression.switchCase(
        Expression.eq(first, Expression.get(LAST_MODE)),
        byMode(first, colours, colour),
        Expression.color(colour(colours.mixed)),
    )
}

internal fun byMode(mode: Expression, colours: MapColours, colour: (ModeAccent) -> Int): Expression =
    Expression.match(
        mode,
        Expression.color(colour(colours.mixed)),
        *colours.modes
            .map { (mode, accent) -> Expression.stop(mode.ordinal, Expression.color(colour(accent))) }
            .toTypedArray(),
    )

internal fun byZoom(far: Float, near: Float): Expression = Expression.interpolate(
    Expression.linear(),
    Expression.zoom(),
    Expression.stop(FAR_ZOOM, far),
    Expression.stop(NEAR_ZOOM, near),
)
