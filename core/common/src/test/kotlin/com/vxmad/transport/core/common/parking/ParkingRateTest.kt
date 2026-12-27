package com.vxmad.transport.core.common.parking

import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.parking.RateUnit.PER_MINUTE
import com.vxmad.transport.core.common.parking.RateUnit.TOTAL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rates are real ones, of 2026-12-27. */
class ParkingRateTest {
    private val jacintoBenavente = listOf(
        rate(0, 30, "0.0409"),
        rate(31, 90, "0.0366"),
        rate(91, 660, "0.0489"),
        rate(661, 1440, "31.25", TOTAL),
    )

    @Test
    fun `the ranges add up, until the maximum of the day`() {
        assertEquals(Money.parse("1.2270"), jacintoBenavente.costOf(30))
        assertEquals(Money.parse("2.3250"), jacintoBenavente.costOf(60))
        // 30 x 0.0409 + 60 x 0.0366 + 150 x 0.0489
        assertEquals(Money.parse("10.7580"), jacintoBenavente.costOf(240))
        assertEquals(Money.parse("31.25"), jacintoBenavente.costOf(660))
        assertEquals(Money.parse("31.25"), jacintoBenavente.costOf(1440))
    }

    @Test
    fun `the order of the rates does not matter`() {
        assertEquals(Money.parse("2.3250"), jacintoBenavente.reversed().costOf(60))
    }

    @Test
    fun `a longer stay than the rates say has no known price`() {
        assertNull(jacintoBenavente.costOf(1441))
        assertNull(listOf(rate(0, 600, "0.05")).costOf(601))
        assertNull(emptyList<ParkingRate>().costOf(60))
    }

    @Test
    fun `some have a price to enter, and then the minutes`() {
        val barco = listOf(rate(0, 1, "0.36", TOTAL), rate(2, 120, "0.06"))

        // 0.36 + 59 x 0.06
        assertEquals(Money.parse("3.90"), barco.costOf(60))
    }

    @Test
    fun `without the first range nobody knows the price`() {
        assertNull(listOf(rate(91, 660, "0.0498"), rate(661, 1440, "31.85", TOTAL)).costOf(120))
    }

    @Test
    fun `a price for a long stay is not that of a short one`() {
        val shop = listOf(rate(1, 721, "66", TOTAL))

        assertNull(shop.costOf(60))
        assertEquals(Money.parse("66"), shop.costOf(721))
        assertEquals(Money.parse("3"), listOf(rate(1, 60, "3", TOTAL)).costOf(60))
    }

    @Test
    fun `ranges on top of each other contradict themselves`() {
        val amparo = listOf(rate(0, 60, "0.053"), rate(0, 1440, "0.032"), rate(61, 420, "29.40", TOTAL))

        assertTrue(amparo.areContradictory())
        assertNull(amparo.costOf(60))
        assertFalse(jacintoBenavente.areContradictory())
        // Some end in the minute in which the next one starts.
        assertFalse(listOf(rate(1, 482, "0.056"), rate(482, 1440, "27", TOTAL)).areContradictory())
    }

    @Test
    fun `the level says how easy it is to park`() {
        assertEquals(
            listOf(ParkingLevel.MANY, ParkingLevel.FEW, ParkingLevel.NONE, ParkingLevel.UNKNOWN),
            listOf(11, 10, 0, null).map { parkingLevel(it) },
        )
    }

    private fun rate(from: Int, to: Int, price: String, unit: RateUnit = PER_MINUTE) =
        ParkingRate(from, to, Money.parse(price)!!, unit)
}
