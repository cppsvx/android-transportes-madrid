package com.vxmad.transport.core.map

import androidx.compose.ui.graphics.Color
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.maplibre.android.geometry.LatLngBounds

class LineFrameTest {
    private val south = GeoPoint(40.40, -3.70)
    private val north = GeoPoint(40.50, -3.71)
    private val west = GeoPoint(40.45, -3.80)
    private val all = LatLngBounds.from(latNorth = 40.50, lonEast = -3.70, latSouth = 40.40, lonWest = -3.80)

    @Test
    fun `every branch is inside`() {
        assertEquals(all, bounds(paths = listOf(listOf(south, north), listOf(south, west))))
    }

    @Test
    fun `the stops are inside too, also without a path`() {
        assertEquals(all, bounds(listOf(west), listOf(listOf(south, north))))
        assertEquals(all, bounds(listOf(west, south, north)))
    }

    @Test
    fun `there is nothing to frame without two places`() {
        assertNull(bounds())
        assertNull(bounds(listOf(south), listOf(listOf(south, south))))
    }

    @Test
    fun `the padding leaves room for the line in a small map`() {
        assertEquals(100, paddingFor(width = 1080f, height = 1800f, wanted = 100f))
        assertEquals(40, paddingFor(width = 1080f, height = 240f, wanted = 100f))
    }

    private fun bounds(stops: List<GeoPoint> = emptyList(), paths: List<List<GeoPoint>> = emptyList()) =
        LinePaths(ModeAccent(Color.White, Color.Black), paths).boundsWith(stops.map(::stopAt))

    private fun stopAt(place: GeoPoint) = Stop(
        mode = TransportMode.METRO,
        id = "$place",
        code = null,
        name = "Sol",
        description = null,
        latitude = place.latitude,
        longitude = place.longitude,
        isWheelchairAccessible = null,
    )
}
