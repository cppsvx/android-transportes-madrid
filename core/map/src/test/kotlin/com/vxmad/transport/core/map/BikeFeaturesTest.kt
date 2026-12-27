package com.vxmad.transport.core.map

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeAvailability
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import org.junit.Assert.assertEquals
import org.junit.Test
import org.maplibre.geojson.Point

class BikeFeaturesTest {
    @Test
    fun `a station keeps its place and what identifies it`() {
        val feature = listOf(station(availability = null)).toBikeFeatures().features().orEmpty().single()

        assertEquals(Point.fromLngLat(-3.7057, 40.4204), feature.geometry())
        assertEquals(BikeStationRef(BikeSystem.BICIMAD, "1406"), feature.toBikeStationRef())
    }

    @Test
    fun `its number is that of the bikes that can be taken now`() {
        val stations = listOf(
            station(BikeAvailability(bikes = 12, docks = 3, canTake = true, canLeave = true)),
            station(BikeAvailability(bikes = 12, docks = 3, canTake = false, canLeave = true)),
            station(BikeAvailability(bikes = 12, docks = 3, canTake = false, canLeave = false)),
            station(availability = null),
        )

        val numbers = stations.toBikeFeatures().features().orEmpty().map { it.getStringProperty("bikes") }

        assertEquals(listOf("12", "0", "–", "–"), numbers)
    }

    private fun station(availability: BikeAvailability?) = GenericBikeStation(
        ref = BikeStationRef(BikeSystem.BICIMAD, "1406"),
        name = "2 - Metro Callao",
        address = null,
        place = GeoPoint(latitude = 40.4204, longitude = -3.7057),
        availability = availability,
    )
}
