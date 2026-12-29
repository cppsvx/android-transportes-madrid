package com.vxmad.transport.core.map

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.parking.CarPark
import com.vxmad.transport.core.common.parking.CarParkNow
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

class TappedTest {
    private val place = GeoPoint(latitude = 40.4204, longitude = -3.7057)

    @Test
    fun `on the same map, a stop, a bike station and a car park are told apart`() {
        val stop = Stop(
            mode = TransportMode.METRO,
            id = "4_12",
            code = null,
            name = "Callao",
            description = null,
            latitude = place.latitude,
            longitude = place.longitude,
            isWheelchairAccessible = true,
        )
        val station = GenericBikeStation(BikeStationRef(BikeSystem.BIBO, "7"), "Palacio", null, place, null)
        val carPark = CarParkNow(
            carPark = CarPark("15", "Jacinto Benavente", null, place, "Centro", emptyList(), null),
            freeSpaces = null,
            ratesFrom = LocalDate(2026, 12, 27),
        )

        assertEquals(Tapped.OneStop(stop.ref), listOf(stop).toFeatures().tapped())
        assertEquals(Tapped.Bike(station.ref), listOf(station).toBikeFeatures().tapped())
        assertEquals(Tapped.CarPark("15"), listOf(carPark).toCarParkFeatures().tapped())
    }

    @Test
    fun `what is none of them is a cluster`() {
        val cluster = Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude))

        val tapped = cluster.toTapped() as Tapped.Cluster

        assertEquals(place.latitude, tapped.place.latitude, 0.0)
        assertEquals(place.longitude, tapped.place.longitude, 0.0)
    }

    private fun FeatureCollection.tapped() = features().orEmpty().single().toTapped()
}
