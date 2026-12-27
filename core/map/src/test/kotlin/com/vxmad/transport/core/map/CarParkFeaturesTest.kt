package com.vxmad.transport.core.map

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.parking.CarPark
import com.vxmad.transport.core.common.parking.CarParkNow
import com.vxmad.transport.core.common.parking.FreeSpaces
import com.vxmad.transport.core.common.parking.ParkingLevel
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.maplibre.geojson.Point
import kotlin.time.Instant

class CarParkFeaturesTest {
    @Test
    fun `a car park keeps its place, its id and its free spaces, and unknown is not none`() {
        val features = listOf(carPark(427), carPark(0), carPark(null)).toCarParkFeatures().features().orEmpty()

        assertEquals(Point.fromLngLat(-3.7034, 40.4143), features.first().geometry())
        assertEquals("15", features.first().toCarParkId())
        assertEquals(listOf("427", "0", "P"), features.map { it.getStringProperty("count") })
        assertEquals(
            listOf(ParkingLevel.MANY, ParkingLevel.NONE, ParkingLevel.UNKNOWN).map { it.ordinal },
            features.map { it.getNumberProperty("level").toInt() },
        )
    }

    private fun carPark(free: Int?) = CarParkNow(
        carPark = CarPark("15", "Jacinto Benavente", null, GeoPoint(40.4143, -3.7034), "Centro", emptyList(), null),
        freeSpaces = free?.let { FreeSpaces(it, Instant.DISTANT_PAST) },
        ratesFrom = LocalDate(2026, 12, 27),
    )
}
