package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavouriteTest {
    @Test
    fun `a favourite stop gives its stop back`() {
        val stop = StopRef(TransportMode.EMT_BUS, "72")

        assertEquals(stop, Favourite.of(stop).toStopRef())
    }

    @Test
    fun `other favourites are not stops`() {
        assertNull(Favourite(FavouriteType.ROUTE, TransportMode.EMT_BUS.name, "27").toStopRef())
        assertNull(Favourite(FavouriteType.STOP, "UNKNOWN", "72").toStopRef())
    }
}
