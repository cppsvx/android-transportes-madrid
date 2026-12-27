package com.vxmad.transport.core.common.bikes

import com.vxmad.transport.core.common.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class BikeLevelTest {
    @Test
    fun `the level depends on the bikes that can be taken`() {
        assertEquals(
            listOf(BikeLevel.NONE, BikeLevel.FEW, BikeLevel.FEW, BikeLevel.MANY),
            listOf(0, 1, 3, 4).map { level(BikeAvailability(it, docks = 5, canTake = true, canLeave = true)) },
        )
        assertEquals(BikeLevel.NONE, level(BikeAvailability(9, docks = 5, canTake = false, canLeave = true)))
    }

    @Test
    fun `a station out of service or without data is not an empty one`() {
        assertEquals(BikeLevel.UNKNOWN, level(BikeAvailability(9, docks = 5, canTake = false, canLeave = false)))
        assertEquals(BikeLevel.UNKNOWN, level(availability = null))
    }

    private fun level(availability: BikeAvailability?) = GenericBikeStation(
        ref = BikeStationRef(BikeSystem.BICIMAD, "1"),
        name = "",
        address = null,
        place = GeoPoint(latitude = 40.4, longitude = -3.7),
        availability = availability,
    ).level
}
