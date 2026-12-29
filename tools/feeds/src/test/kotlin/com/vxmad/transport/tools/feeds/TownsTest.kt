package com.vxmad.transport.tools.feeds

import com.vxmad.transport.core.common.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class TownsTest {
    @Test
    fun `the centre is that of the main town and not that of the municipality`() {
        val towns = townsOf(
            listOf(
                line("Palma de Mallorca", "ADM3", "07040", 39.6, population = 443_196),
                line("Palma", "PPLA", "07040", 39.56939, population = 438_234),
                line("Son Sardina", "PPL", "07040", 39.62, population = 2_000),
                line("Son Gotleu", "PPLX", "07040", 39.58),
            ),
        ).all

        assertEquals("Palma", towns.single().town.name)
        assertEquals(GeoPoint(39.569, 0.0), towns.single().town.centre)
        assertEquals(listOf(GeoPoint(39.58, 0.0)), towns.single().districts)
    }

    @Test
    fun `without a main town it is the one with the same name, or else the largest one`() {
        val towns = townsOf(
            listOf(
                line("Sevilla la Nueva", "ADM3", "28141", 1.0),
                line("Sevilla La Nueva", "PPL", "28141", 2.0),
                line("Rosario, El", "ADM3", "38032", 3.0, zone = "Atlantic/Canary"),
                line("Machado", "PPL", "38032", 4.0, population = 10, zone = "Atlantic/Canary"),
                line("La Esperanza", "PPL", "38032", 5.0, population = 20, zone = "Atlantic/Canary"),
                line("Nowhere", "ADM3", "99999", 6.0),
            ),
        ).all.map { it.town }

        assertEquals(listOf("Sevilla La Nueva", "El Rosario", "Nowhere"), towns.map { it.name })
        assertEquals(listOf(2.0, 5.0, 6.0), towns.map { it.centre.latitude })
        assertEquals("Atlantic/Canary", towns[1].timeZone.id)
    }

    @Test
    fun `the article goes first, in each of the names of the town`() {
        val names = mapOf(
            "Rosario, El" to "El Rosario",
            "Eliana, l'" to "L'Eliana",
            "Coves de Vinromà, les" to "Les Coves de Vinromà",
            "Pinós, el/Pinoso" to "El Pinós/Pinoso",
            "Lorcha/Orxa, l'" to "Lorcha/L'Orxa",
            "Dulantzi / Alegría" to "Dulantzi / Alegría",
        )
        val lines = names.keys.mapIndexed { index, name -> line(name, "ADM3", "0000$index", 1.0) }

        assertEquals(names.values.toList(), townsOf(lines).all.map { it.town.name })
    }

    private fun line(
        name: String,
        kind: String,
        municipality: String,
        latitude: Double,
        population: Int = 0,
        zone: String = "Europe/Madrid",
    ) = listOf(
        "1", name, name, "", "$latitude", "0.0", "P", kind, "ES", "", "", "", municipality, "", "$population",
        "", "", zone, "2026-01-01",
    ).joinToString("\t")
}
