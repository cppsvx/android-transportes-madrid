package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** In Madrid, 0.0001 degrees are 11.1 metres to the north and 8.5 metres to the east. */
class PathSimplifierTest {
    private val start = GeoPoint(40.4000, -3.7000)
    private val end = GeoPoint(40.4000, -3.6900)

    @Test
    fun `leaves out only the points that are near the line`() {
        val near = GeoPoint(40.4001, -3.6970)
        val far = GeoPoint(40.4003, -3.6940)

        assertEquals(listOf(start, far, end), listOf(start, near, far, end).simplified(toleranceMetres = 20.0))
    }

    @Test
    fun `measures the longitude in metres of its latitude`() {
        val north = GeoPoint(40.4100, -3.7000)
        val east = GeoPoint(40.4050, -3.6999)

        assertEquals(listOf(start, north), listOf(start, east, north).simplified(toleranceMetres = 9.0))
        assertEquals(listOf(start, east, north), listOf(start, east, north).simplified(toleranceMetres = 8.0))
    }

    @Test
    fun `keeps the shape of a circular line`() {
        val corners = listOf(start, end, GeoPoint(40.4100, -3.6900), GeoPoint(40.4100, -3.7000), start)

        assertEquals(corners, corners.simplified(toleranceMetres = 20.0))
    }

    @Test
    fun `keeps the place where a path turns back`() {
        val beyondTheEnd = GeoPoint(40.4000, -3.6800)

        assertEquals(
            listOf(start, beyondTheEnd, end),
            listOf(start, beyondTheEnd, end).simplified(toleranceMetres = 20.0),
        )
    }

    @Test
    fun `a path without points in the middle does not change`() {
        listOf(emptyList(), listOf(start), listOf(start, end)).forEach { path ->
            assertEquals(path, path.simplified(toleranceMetres = 1_000.0))
            assertEquals(path, path.simplifiedForZoom(0.0))
        }
    }

    @Test
    fun `a real line keeps its ends at every zoom`() {
        val path = decodePolyline(emtLine27())

        for (zoom in 0..20) {
            val simplified = path.simplifiedForZoom(zoom.toDouble())
            assertEquals(path.first(), simplified.first())
            assertEquals(path.last(), simplified.last())
        }
    }

    @Test
    fun `a real line has more points the closer it is seen`() {
        val path = decodePolyline(emtLine27())

        val sizes = listOf(0.0, 10.0, 12.0, 14.0, 16.0).map { path.simplifiedForZoom(it).size }

        assertEquals(sizes.distinct().sorted(), sizes)
        assertTrue(sizes.last() < path.size)
    }

    @Test
    fun `the tolerance is half a dp of the map`() {
        // At zoom 12 half a dp is 7.3 metres here, and at zoom 11 it is 14.6.
        val path = listOf(start, GeoPoint(40.4001, -3.6950), end)

        assertEquals(path, path.simplifiedForZoom(12.0))
        assertEquals(listOf(start, end), path.simplifiedForZoom(11.0))
    }
}
