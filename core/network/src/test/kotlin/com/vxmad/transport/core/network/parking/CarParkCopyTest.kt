package com.vxmad.transport.core.network.parking

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.parking.CarPark
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import com.vxmad.transport.core.common.parking.costOf
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarParkCopyTest {
    @Test
    fun `a copy is the same after it is written and read`() {
        val rates = listOf(
            ParkingRate(0, 30, Money.parse("0.0409")!!, RateUnit.PER_MINUTE),
            ParkingRate(31, 1440, Money.parse("31.25")!!, RateUnit.TOTAL),
        )
        val carPark = CarPark("15", "Jacinto Benavente", "Plaza J. Benavente", GeoPoint(40.41, -3.70), "Centro", rates)
        val copy = CarParkCopy(LocalDate(2026, 12, 27), listOf(carPark, carPark.copy(id = "3", address = null)))

        assertEquals(copy, CarParkCopy.fromJson(copy.toJson()))
    }

    @Test
    fun `the copy of the app has the car parks of the city, each one once and with its district`() {
        val carParks = CarParkCopy.ofTheApp().carParks

        assertTrue("${carParks.size}", carParks.size > 70)
        assertEquals(carParks.size, carParks.map { it.id }.toSet().size)
        assertEquals(carParks.size, carParks.map { it.name }.toSet().size)
        assertEquals(emptyList<CarPark>(), carParks.filter { it.district.isEmpty() || it.name.isBlank() })
        val strange = carParks.filter { it.place.latitude !in 40.35..40.53 || it.place.longitude !in -3.79..-3.58 }
        assertEquals(emptyList<CarPark>(), strange)
    }

    @Test
    fun `three car parks of the app have the prices of the service`() {
        val prices = CarParkCopy.ofTheApp().carParks.associate { it.name to it.rates.costOf(60)?.toBigDecimal() }

        assertEquals("2.3250", prices.getValue("Jacinto Benavente").toString())
        assertEquals("2.4180", prices.getValue("Plaza Mayor").toString())
        assertEquals("2.4270", prices.getValue("Santo Domingo").toString())
    }
}
