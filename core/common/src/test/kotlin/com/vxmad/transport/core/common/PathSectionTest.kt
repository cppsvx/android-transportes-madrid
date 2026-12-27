package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class PathSectionTest {
    /** To the east along a parallel, to the north, and back to the west. */
    private val path = listOf(
        GeoPoint(40.0, -3.0),
        GeoPoint(40.0, -2.9),
        GeoPoint(40.1, -2.9),
        GeoPoint(40.1, -3.0),
    )

    @Test
    fun `it starts and ends next to the stops, also in the middle of a segment`() {
        val section = path.sectionBetween(GeoPoint(40.0001, -2.95), GeoPoint(40.05, -2.8999))

        assertSame(listOf(GeoPoint(40.0, -2.95), GeoPoint(40.0, -2.9), GeoPoint(40.05, -2.9)), section)
    }

    @Test
    fun `both ends can be in the same segment`() {
        val section = path.sectionBetween(GeoPoint(40.0, -2.98), GeoPoint(40.0, -2.92))

        assertSame(listOf(GeoPoint(40.0, -2.98), GeoPoint(40.0, -2.92)), section)
    }

    @Test
    fun `a path that comes back is followed in its direction`() {
        val stop = GeoPoint(40.0, -2.95)
        val other = GeoPoint(40.0, -2.92)
        // It goes along the street, and returns along the same one.
        val there = listOf(GeoPoint(40.0, -3.0), GeoPoint(40.0, -2.9))
        val roundTrip = there + GeoPoint(40.0, -3.0)

        assertSame(listOf(stop, other), roundTrip.sectionBetween(stop, other))
        assertSame(listOf(other, GeoPoint(40.0, -2.9), stop), roundTrip.sectionBetween(other, stop))
    }

    @Test
    fun `a path that is published backwards is turned around`() {
        val section = path.asReversed().sectionBetween(GeoPoint(40.0, -2.95), GeoPoint(40.05, -2.9))

        assertSame(listOf(GeoPoint(40.0, -2.95), GeoPoint(40.0, -2.9), GeoPoint(40.05, -2.9)), section)
    }

    @Test
    fun `a path without segments is given as it is`() {
        assertEquals(emptyList<GeoPoint>(), emptyList<GeoPoint>().sectionBetween(path[0], path[1]))
        assertEquals(path.take(1), path.take(1).sectionBetween(path[0], path[1]))
    }

    private fun assertSame(expected: List<GeoPoint>, actual: List<GeoPoint>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (one, other) -> assertEquals(0.0, one.metresTo(other), 0.5) }
    }
}
