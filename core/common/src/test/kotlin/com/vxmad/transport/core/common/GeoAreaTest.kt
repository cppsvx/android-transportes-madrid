package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun `two areas overlap if they share a part, also when one is inside the other`() {
        val region = GeoArea(south = 39.88, west = -4.58, north = 41.17, east = -3.05)
        val getafe = GeoArea(south = 40.30, west = -3.74, north = 40.31, east = -3.73)
        val valencia = GeoArea(south = 39.45, west = -0.40, north = 39.49, east = -0.35)
        val toledoAndTheSouthOfMadrid = GeoArea(south = 39.80, west = -4.10, north = 40.10, east = -3.60)
        // At the latitude of Madrid, but in Castellón.
        val morella = GeoArea(south = 40.60, west = -0.12, north = 40.63, east = -0.08)

        listOf(getafe, toledoAndTheSouthOfMadrid).forEach {
            assertTrue("$it", region.overlaps(it) && it.overlaps(region))
        }
        listOf(valencia, morella).forEach { assertFalse("$it", region.overlaps(it) || it.overlaps(region)) }
    }
}
