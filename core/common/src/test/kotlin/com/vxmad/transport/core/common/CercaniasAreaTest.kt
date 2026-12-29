package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CercaniasAreaTest {
    @Test
    fun `the id of a route says its area`() {
        assertEquals(CercaniasArea.MADRID, cercanias("10T0001C1").area)
        assertEquals(CercaniasArea.VALENCIA, cercanias("40T0002C1").area)
    }

    @Test
    fun `a new area has a code, but no name`() {
        assertEquals("99", cercanias("99T0001C1").areaCode)
        assertNull(cercanias("99T0001C1").area)
    }

    @Test
    fun `the other modes and the other ids have no area`() {
        assertNull(RouteRef(TransportMode.EMT_BUS, "10T0001C1").areaCode)
        assertNull(cercanias("C1").areaCode)
    }

    @Test
    fun `only the other networks of Cercanias are not of Madrid`() {
        assertTrue(cercanias("10T0001C1").isOfMadrid)
        assertTrue(RouteRef(TransportMode.EMT_BUS, "40T0002C1").isOfMadrid)
        assertFalse(cercanias("40T0002C1").isOfMadrid)
        assertFalse(cercanias("99T0001C1").isOfMadrid)
    }

    private fun cercanias(id: String) = RouteRef(TransportMode.CERCANIAS, id)
}
