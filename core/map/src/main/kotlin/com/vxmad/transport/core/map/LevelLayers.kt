package com.vxmad.transport.core.map

import androidx.compose.ui.graphics.toArgb
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.geojson.Feature

/** What the bike stations and the car parks have in common: a colour for each level, and a number. */
private const val LEVEL_PROPERTY = "level"
private const val COUNT_PROPERTY = "count"

/** From this zoom on, the circles are big enough for a number. */
private const val COUNT_ZOOM = 14f
private const val COUNT_SIZE = 12f

internal fun Feature.addLevel(level: Enum<*>, count: String) {
    addNumberProperty(LEVEL_PROPERTY, level.ordinal)
    addStringProperty(COUNT_PROPERTY, count)
}

/** The number of each feature of [source], over its circle. */
internal fun countLayer(id: String, source: String, colours: Map<out Enum<*>, ModeAccent>) = SymbolLayer(id, source)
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

/** [colours] must have all the levels. */
internal fun byLevel(colours: Map<out Enum<*>, ModeAccent>, colour: (ModeAccent) -> Int): Expression =
    Expression.match(
        Expression.get(LEVEL_PROPERTY),
        Expression.color(colour(colours.values.last())),
        *colours
            .map { (level, accent) -> Expression.stop(level.ordinal, Expression.color(colour(accent))) }
            .toTypedArray(),
    )
