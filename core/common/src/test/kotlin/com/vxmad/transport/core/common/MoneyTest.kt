package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class MoneyTest {
    @Test
    fun `reads prices with up to four decimals`() {
        assertEquals(Money.ofCents(325), Money.parse("3.2500"))
        assertEquals(BigDecimal("0.0409"), Money.parse(" 0.0409 ")?.toBigDecimal())
        listOf("", "gratis", "-1.50", "1,50").forEach { assertNull(it, Money.parse(it)) }
    }

    @Test
    fun `adds and multiplies without losing decimals`() {
        val price = Money.parse("0.0409")!! * 30 + Money.parse("0.0366")!! * 30

        assertEquals(BigDecimal("2.3250"), price.toBigDecimal())
        assertTrue(price > Money.ofCents(232))
    }
}
