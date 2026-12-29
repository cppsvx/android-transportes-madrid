package com.vxmad.transport.core.map

import androidx.compose.ui.graphics.Color
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.maplibre.geojson.LineString

class LineFeaturesTest {
    private val start = GeoPoint(40.40, -3.70)
    private val corner = GeoPoint(40.41, -3.70)
    private val end = GeoPoint(40.41, -3.69)

    @Test
    fun `each path is a line, with its points in order`() {
        val paths = listOf(listOf(start, corner, end), listOf(end, start))

        assertEquals(paths, drawn(paths))
    }

    @Test
    fun `the points that change nothing are left out`() {
        val middle = GeoPoint(40.405, -3.70)

        assertEquals(listOf(listOf(start, corner, end)), drawn(listOf(listOf(start, middle, corner, end))))
    }

    @Test
    fun `a path without two points is not drawn`() {
        assertEquals(emptyList<Any>(), drawn(listOf(emptyList(), listOf(start))))
    }

    /** The points of each feature. */
    private fun drawn(paths: List<List<GeoPoint>>) =
        LinePaths(ModeAccent(Color.White, Color.Black), paths).toFeatures().features().orEmpty().map { feature ->
            val line = feature.geometry() as LineString
            line.coordinates().map { GeoPoint(it.latitude(), it.longitude()) }
        }
}
