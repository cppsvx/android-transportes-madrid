package com.vxmad.transport.core.map

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.maplibre.geojson.LineString

class LineFeaturesTest {
    private val start = GeoPoint(40.40, -3.70)
    private val corner = GeoPoint(40.41, -3.70)
    private val end = GeoPoint(40.41, -3.69)

    @Test
    fun `each path is a line of its mode, with its points in order`() {
        val features = features(listOf(start, corner, end), listOf(end, start))

        assertEquals(listOf(listOf(start, corner, end), listOf(end, start)), features.map { it.second })
        assertEquals(setOf(TransportMode.METRO.ordinal), features.map { it.first }.toSet())
    }

    @Test
    fun `the points that change nothing are left out`() {
        val middle = GeoPoint(40.405, -3.70)

        assertEquals(listOf(start, corner, end), features(listOf(start, middle, corner, end)).single().second)
    }

    @Test
    fun `a path without two points is not drawn`() {
        assertEquals(emptyList<Any>(), features(emptyList(), listOf(start)))
    }

    /** The mode and the points of each feature. */
    private fun features(vararg paths: List<GeoPoint>) =
        LinePaths(TransportMode.METRO, paths.toList()).toFeatures().features().orEmpty().map { feature ->
            val line = feature.geometry() as LineString
            feature.getNumberProperty(MODE_PROPERTY).toInt() to
                line.coordinates().map { GeoPoint(it.latitude(), it.longitude()) }
        }
}
