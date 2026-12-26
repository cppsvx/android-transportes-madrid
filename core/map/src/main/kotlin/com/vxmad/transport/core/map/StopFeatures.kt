package com.vxmad.transport.core.map

import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** The name of the [TransportMode] of a feature, which decides its colours. */
internal const val MODE_PROPERTY = "mode"

private const val STOP_ID_PROPERTY = "stopId"

/** The stops as the map library wants them. Each one keeps what identifies it, for when it is tapped. */
internal fun List<Stop>.toFeatures(): FeatureCollection = FeatureCollection.fromFeatures(
    map { stop ->
        Feature.fromGeometry(Point.fromLngLat(stop.longitude, stop.latitude)).apply {
            addStringProperty(MODE_PROPERTY, stop.mode.name)
            addStringProperty(STOP_ID_PROPERTY, stop.id)
        }
    },
)

/** Null if the feature is not a stop. */
internal fun Feature.toStopRef(): StopRef? {
    val mode = textOf(MODE_PROPERTY)?.let { name -> TransportMode.entries.find { it.name == name } }
    val id = textOf(STOP_ID_PROPERTY)
    return if (mode != null && id != null) StopRef(mode, id) else null
}

private fun Feature.textOf(property: String): String? =
    if (hasNonNullValueForProperty(property)) getStringProperty(property) else null
