package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoAreaTest {
    @Test
    fun `an area grows the same distance on every side`() {
        val area = GeoArea(south = 40.0, west = -4.0, north = 40.0, east = -4.0).grownBy(kilometres = 111.195)

        assertEquals(39.0, area.south, 0.001)
        assertEquals(41.0, area.north, 0.001)
        // At this latitude a degree to the east is shorter.
        assertEquals(-5.305, area.west, 0.001)
        assertEquals(-2.695, area.east, 0.001)
    }
}
