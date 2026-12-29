package com.vxmad.transport.core.network.fares

import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.fares.FareKind
import com.vxmad.transport.core.common.fares.FareProduct
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The prices here are typed again from the official pages, to find mistakes in the file. */
class FareFileTest {
    private val fares = faresOfTheApp()
    private val today = LocalDate(2026, 12, 27)
    private val newYear = LocalDate(2027, 1, 1)

    @Test
    fun `metro and bus share the tickets of ten trips and the passes`() {
        assertEquals(listOf("7.30"), prices("metrobus"))
        assertEquals(setOf(TransportMode.METRO, TransportMode.EMT_BUS), product("metrobus").modes)
        assertEquals(
            listOf("32.70", "38.20", "43.20", "49.20", "49.20", "49.20", "66.30", "79.00"),
            prices("pass_30_days"),
        )
        assertEquals(TransportMode.entries.toSet(), product("pass_30_days").modes)
        assertEquals(listOf("28.70", "32.70", "38.20", "43.20", "49.20", "53.70"), prices("pass_30_days_zones"))
        assertEquals(listOf("10.00"), prices("pass_young"))
        assertEquals(listOf("1.50"), prices("emt_single"))
    }

    @Test
    fun `the single ticket of zone A has one price from 2027`() {
        val single = product("metro_a")

        val now = single.pricesOn(today).single()
        assertEquals(listOf(Money.ofCents(150), Money.ofCents(200)), listOf(now.price, now.upTo))
        val later = single.pricesOn(newYear).single()
        assertEquals(listOf(Money.ofCents(150), null), listOf(later.price, later.upTo))
        // The app already says what is going to change.
        assertEquals(2, single.pricesFrom(today).size)
    }

    @Test
    fun `the light metro ML2 and ML3 has its own prices`() {
        assertEquals(listOf("2.00"), prices("metro_west"))
        assertEquals(listOf("7.30"), prices("metro_west_ten"))
    }

    @Test
    fun `cercanias goes by the number of zones`() {
        val single = listOf("1.70", "1.85", "2.60", "3.40", "4.05", "5.50")
        assertEquals(single, prices("cercanias_single"))
        assertEquals("1 o 2 zonas", product("cercanias_single").prices.first().label?.es)
        assertEquals("7 zonas", product("cercanias_single").prices.last().label?.es)
        assertEquals(listOf("10.00", "13.70", "18.55", "24.30", "28.55", "38.45"), prices("bonotren"))
        assertEquals(listOf("8.70", "17.40"), prices("cercanias_green"))
    }

    @Test
    fun `an interurban bus costs the same on board for any zones, and ten trips do not`() {
        assertEquals(listOf("1.50", "3.00"), prices("interurban_single"))
        assertEquals(listOf("5.10", "7.30", "9.60", "13.80", "17.80", "22.40"), prices("interurban_ten"))
    }

    @Test
    fun `every mode has something to pay one trip with, and the fares are of this year and the next one`() {
        TransportMode.entries.forEach { mode ->
            listOf(today, newYear, LocalDate(2027, 12, 31)).forEach { day ->
                val single = fares.of(mode, day).first()
                assertEquals("$mode", FareKind.SINGLE, single.kind)
                assertTrue("$mode $day", single.pricesOn(day).isNotEmpty())
                assertFalse("$mode $day", fares.isOutOfDate(mode, day))
            }
            assertTrue("$mode", fares.isOutOfDate(mode, LocalDate(2028, 1, 1)))
        }
    }

    @Test
    fun `every fare is complete`() {
        assertEquals(fares.products.size, fares.products.map { it.id }.toSet().size)
        fares.products.forEach { product ->
            val texts = listOfNotNull(product.name, product.note, product.source.name, product.source.url) +
                product.prices.mapNotNull { it.label }
            assertTrue(product.id, texts.all { it.es.isNotBlank() && it.en.isNotBlank() })
            assertTrue(product.id, product.modes.isNotEmpty() && product.prices.isNotEmpty())
            // Several prices of the same day need a label to tell them apart.
            assertTrue(product.id, product.pricesOn(newYear).let { on -> on.size < 2 || on.all { it.label != null } })
            assertTrue(product.id, product.prices.all { price -> price.upTo?.let { it > price.price } != false })
        }
    }

    @Test
    fun `only what is free costs nothing`() {
        val free = fares.products.filter { product -> product.prices.any { it.price == Money.ZERO } }

        assertEquals(setOf("pass_free", "cercanias_children"), free.map { it.id }.toSet())
    }

    private fun product(id: String): FareProduct = fares.products.single { it.id == id }

    private fun prices(id: String) =
        product(id).pricesOn(newYear).map { it.price.toBigDecimal().setScale(2).toPlainString() }
}
