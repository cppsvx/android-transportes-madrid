package com.vxmad.transport.core.network.weather

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.madrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** With the real list of the app. */
class TownFileTest {
    private val towns = townsOfTheApp()

    @Test
    fun `it has all the municipalities, with a name`() {
        assertTrue("${towns.all.size}", towns.all.size > 8_100)
        assertTrue(towns.all.none { it.town.name.isBlank() })
    }

    @Test
    fun `no name has its article at the end`() {
        // Not every comma is wrong: there is "Saus, Camallera i Llampaies".
        val articleAtTheEnd = Regex(", \\S{1,3} *(/|$)")
        assertEquals(emptyList<String>(), towns.all.map { it.town.name }.filter(articleAtTheEnd::containsMatchIn))
    }

    @Test
    fun `it knows in which town a place is`() {
        val places = mapOf(
            "Toledo" to GeoPoint(39.8628, -4.0273),
            "Madrid" to GeoPoint(40.4200, -3.7000),
            "Sevilla" to GeoPoint(37.3861, -5.9926),
            "Alcobendas" to GeoPoint(40.5400, -3.6400),
        )
        places.forEach { (name, place) -> assertEquals(name, towns.nearestTo(place)?.name) }
    }

    @Test
    fun `the districts of a city are in it`() {
        // Vallecas, which is almost as near to Coslada and Rivas.
        assertEquals(madrid, towns.nearestTo(GeoPoint(40.3800, -3.6200)))
    }

    @Test
    fun `each town has its time zone`() {
        assertEquals("Atlantic/Canary", towns.nearestTo(GeoPoint(28.4636, -16.2518))?.timeZone?.id)
    }

    @Test
    fun `out of Spain there is no town`() {
        listOf(GeoPoint(48.8566, 2.3522), GeoPoint(38.7223, -9.1393), GeoPoint(0.0, 0.0)).forEach {
            assertNull("$it", towns.nearestTo(it))
        }
    }

    @Test
    fun `what is written is what is read`() {
        assertEquals(towns.all, townsFromText(towns.toText()).all)
    }
}
