package com.vxmad.transport.core.map

import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point

class StopFeaturesTest {
    private val stop = Stop(
        mode = TransportMode.CERCANIAS,
        id = "18000",
        code = null,
        name = "Madrid-Atocha Cercanías",
        description = null,
        latitude = 40.4066,
        longitude = -3.6908,
        isWheelchairAccessible = true,
    )

    @Test
    fun `a stop is in its place, and can be found again`() {
        val feature = listOf(stop).toFeatures().features().orEmpty().single()

        val point = feature.geometry() as Point
        assertEquals(40.4066, point.latitude(), 0.0)
        assertEquals(-3.6908, point.longitude(), 0.0)
        assertEquals(stop.ref, feature.toStopRef())
    }

    @Test
    fun `stops of two modes with the same id are different`() {
        val features = listOf(stop, stop.copy(mode = TransportMode.EMT_BUS)).toFeatures().features().orEmpty()

        assertEquals(
            listOf(StopRef(TransportMode.CERCANIAS, "18000"), StopRef(TransportMode.EMT_BUS, "18000")),
            features.map { it.toStopRef() },
        )
    }

    @Test
    fun `a cluster is not a stop`() {
        val cluster = Feature.fromGeometry(Point.fromLngLat(0.0, 0.0))
        cluster.addNumberProperty("point_count", 12)

        assertNull(cluster.toStopRef())
    }
}
