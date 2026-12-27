package com.vxmad.transport.core.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.vxmad.transport.core.common.bikes.BikeLevel
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.bikes.level
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** The source and the layer of the bike stations. */
internal const val BIKES = "bikes"
private const val BIKE_COUNTS = "bike-counts"

private const val SYSTEM_PROPERTY = "system"
private const val ID_PROPERTY = "stationId"
private const val LEVEL_PROPERTY = "level"
private const val COUNT_PROPERTY = "bikes"

/** From this zoom on, the circles are big enough for a number. */
private const val COUNT_ZOOM = 14f
private const val COUNT_SIZE = 12f

private const val BORDER_WIDTH = 1f
private const val RING_WIDTH = 3f

/**
 * Adds the layers of the bike stations, which are empty until [showBikes]. As in [withStops], without
 * [hasFonts] there are no numbers.
 */
internal fun Style.Builder.withBikes(
    colours: Map<BikeLevel, ModeAccent>,
    rings: Map<BikeSystem, Color>,
    hasFonts: Boolean,
): Style.Builder {
    val border = byLevel(colours) { it.content.toArgb() }
    withSource(GeoJsonSource(BIKES))
    withLayer(
        CircleLayer(BIKES, BIKES).withProperties(
            circleColor(byLevel(colours) { it.container.toArgb() }),
            circleStrokeColor(rings.orElse(border) { Expression.color(it.toArgb()) }),
            circleStrokeWidth(rings.orElse(Expression.literal(BORDER_WIDTH)) { Expression.literal(RING_WIDTH) }),
            circleRadius(byZoom(far = 3f, near = 15f)),
        ),
    )
    return if (hasFonts) withLayer(countLayer(colours)) else this
}

/** Does nothing if another style is taking the place of this one. */
internal fun Style.showBikes(stations: FeatureCollection) {
    if (isFullyLoaded) getSourceAs<GeoJsonSource>(BIKES)?.setGeoJson(stations)
}

/** The stations as the map library wants them. Each one keeps what identifies it, for when it is tapped. */
internal fun List<GenericBikeStation>.toBikeFeatures(): FeatureCollection = FeatureCollection.fromFeatures(
    map { station ->
        Feature.fromGeometry(Point.fromLngLat(station.place.longitude, station.place.latitude)).apply {
            addStringProperty(SYSTEM_PROPERTY, station.ref.system.name)
            addStringProperty(ID_PROPERTY, station.ref.id)
            addNumberProperty(LEVEL_PROPERTY, station.level.ordinal)
            addStringProperty(COUNT_PROPERTY, station.countText())
        }
    },
)

internal fun Feature.toBikeStationRef() =
    BikeStationRef(BikeSystem.valueOf(getStringProperty(SYSTEM_PROPERTY)), getStringProperty(ID_PROPERTY))

/** Without a number, it is a station that cannot be used. */
private fun GenericBikeStation.countText(): String = when (level) {
    BikeLevel.UNKNOWN -> "–"
    BikeLevel.NONE -> "0"
    BikeLevel.FEW, BikeLevel.MANY -> availability?.bikes.toString()
}

private fun countLayer(colours: Map<BikeLevel, ModeAccent>) = SymbolLayer(BIKE_COUNTS, BIKES)
    .withProperties(
        textField(Expression.get(COUNT_PROPERTY)),
        textFont(arrayOf(COUNT_FONT)),
        textSize(COUNT_SIZE),
        textColor(byLevel(colours) { it.content.toArgb() }),
        // As in the clusters of stops.
        textAllowOverlap(true),
        textIgnorePlacement(true),
    )
    .apply { minZoom = COUNT_ZOOM }

/** [value] for the stations of the operators with a ring, and [other] for the rest. */
private fun Map<BikeSystem, Color>.orElse(other: Expression, value: (Color) -> Expression): Expression =
    // The library does not accept a choice without options.
    if (isEmpty()) {
        other
    } else {
        val stops = map { (system, ring) -> Expression.stop(system.name, value(ring)) }
        Expression.match(Expression.get(SYSTEM_PROPERTY), other, *stops.toTypedArray())
    }

private fun byLevel(colours: Map<BikeLevel, ModeAccent>, colour: (ModeAccent) -> Int): Expression =
    Expression.match(
        Expression.get(LEVEL_PROPERTY),
        Expression.color(colour(colours.getValue(BikeLevel.UNKNOWN))),
        *colours
            .map { (level, accent) -> Expression.stop(level.ordinal, Expression.color(colour(accent))) }
            .toTypedArray(),
    )
