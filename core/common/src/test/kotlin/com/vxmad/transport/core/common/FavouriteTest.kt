package com.vxmad.transport.core.common

import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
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
    fun `a favourite bike station gives its station back, and it is not a stop`() {
        val station = BikeStationRef(BikeSystem.BIBO, "522105720")

        assertEquals(station, Favourite.of(station).toBikeStationRef())
        assertNull(Favourite.of(station).toStopRef())
        assertNull(Favourite.of(StopRef(TransportMode.EMT_BUS, "72")).toBikeStationRef())
        assertNull(Favourite(FavouriteType.BIKE_STATION, "UNKNOWN", "1").toBikeStationRef())
    }

    @Test
    fun `other favourites are not stops`() {
        assertNull(Favourite(FavouriteType.ROUTE, TransportMode.EMT_BUS.name, "27").toStopRef())
        assertNull(Favourite(FavouriteType.STOP, "UNKNOWN", "72").toStopRef())
    }
}
