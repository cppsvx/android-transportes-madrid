package com.vxmad.transport.core.map

import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** The position of the [TransportMode] of a feature: a number, so that a cluster can compare its stops. */
internal const val MODE_PROPERTY = "mode"

private const val STOP_ID_PROPERTY = "stopId"

/** The stops as the map library wants them. Each one keeps what identifies it, for when it is tapped. */
internal fun List<Stop>.toFeatures(): FeatureCollection = FeatureCollection.fromFeatures(
    map { stop ->
        Feature.fromGeometry(Point.fromLngLat(stop.longitude, stop.latitude)).apply {
            addNumberProperty(MODE_PROPERTY, stop.mode.ordinal)
            addStringProperty(STOP_ID_PROPERTY, stop.id)
        }
    },
)

/** Null if the feature is not a stop, but a cluster. */
internal fun Feature.toStopRef(): StopRef? {
    if (!hasNonNullValueForProperty(MODE_PROPERTY) || !hasNonNullValueForProperty(STOP_ID_PROPERTY)) return null
    val mode = TransportMode.entries[getNumberProperty(MODE_PROPERTY).toInt()]
    return StopRef(mode, getStringProperty(STOP_ID_PROPERTY))
}
