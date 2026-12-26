package com.vxmad.transport.core.common.search

import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.TransportMode.CERCANIAS
import com.vxmad.transport.core.common.TransportMode.EMT_BUS
import com.vxmad.transport.core.common.TransportMode.INTERURBAN_BUS
import com.vxmad.transport.core.common.TransportMode.METRO
import org.junit.Assert.assertEquals
import org.junit.Test

class StopSearchIndexTest {
    @Test
    fun `accents and capital letters do not matter`() {
        val stops = listOf(stop("Sol"), stop("Chamartín"), stop("Peñagrande"))

        assertEquals(listOf("Sol"), search("Sól", stops))
        assertEquals(listOf("Sol"), search("SOL", stops))
        assertEquals(listOf("Chamartín"), search("chamartin", stops))
        assertEquals(listOf("Peñagrande"), search("penagrande", stops))
        assertEquals(listOf("Peñagrande"), search("PEÑA", stops))
    }

    @Test
    fun `accents typed as separate characters do not matter`() {
        assertEquals(listOf("Chamartín"), search("Chamarti\u0301n", listOf(stop("Chamartín"))))
    }

    @Test
    fun `the start of each word is enough, in any order`() {
        val stops = listOf(stop("Paseo De La Habana - Menéndez Pidal"), stop("Pidal"))

        assertEquals(listOf("Paseo De La Habana - Menéndez Pidal"), search("pid haba", stops))
        assertEquals(emptyList<String>(), search("abana", stops))
    }

    @Test
    fun `abbreviations match their long form, both ways`() {
        val short = stop("PZA.CASTILLA")
        val long = stop("Plaza de Castilla")

        assertEquals(setOf("PZA.CASTILLA", "Plaza de Castilla"), search("plaza castilla", listOf(short, long)).toSet())
        assertEquals(setOf("PZA.CASTILLA", "Plaza de Castilla"), search("pza castilla", listOf(short, long)).toSet())
        assertEquals(listOf("EST. ATOCHA"), search("estación de atocha", listOf(stop("EST. ATOCHA"))))
        assertEquals(listOf("EST. ATOCHA"), search("estac", listOf(stop("EST. ATOCHA"))))
    }

    @Test
    fun `an abbreviation joined to the next word is found`() {
        val stops = listOf(stop("PºEXTREMADURA-CUATRO VIENTOS"), stop("Mª AUXILIADORA"))

        assertEquals(listOf("PºEXTREMADURA-CUATRO VIENTOS"), search("extremadura", stops))
        assertEquals(listOf("PºEXTREMADURA-CUATRO VIENTOS"), search("paseo extremadura", stops))
        assertEquals(listOf("Mª AUXILIADORA"), search("maría aux", stops))
    }

    @Test
    fun `an abbreviation does not match the start of a longer word`() {
        // "sta" is "santa", but not "santander".
        assertEquals(listOf("Santa Gema"), search("sta", listOf(stop("Santander"), stop("Santa Gema"))))
    }

    @Test
    fun `a filler counts only when there is nothing else`() {
        val stops = listOf(stop("La Latina"), stop("Sol"))

        assertEquals(listOf("La Latina"), search("la", stops))
        assertEquals(listOf("Sol"), search("el sol", stops))
    }

    @Test
    fun `the description is an alias, after the names`() {
        val stops = listOf(
            stop("CENTRO SALUD", description = "Avda Ramón y Cajal 1"),
            stop("Ramón Y Cajal"),
        )

        assertEquals(listOf("Ramón Y Cajal", "CENTRO SALUD"), search("ramon cajal", stops))
        assertEquals(listOf("CENTRO SALUD"), search("salud avenida", stops))
    }

    @Test
    fun `the best matches go first, and then the Spanish alphabet`() {
        val names = listOf("Cuesta Sol", "Solano", "Sol", "Soñar", "Sonido", "Sol Alto")

        assertEquals(listOf("Sol", "Sol Alto", "Solano", "Cuesta Sol"), search("sol", names.map { stop(it) }))
        assertEquals(listOf("Sonido", "Soñar"), search("son", names.map { stop(it) }))
    }

    @Test
    fun `the results are grouped by mode, each with its limit`() {
        val stops = listOf(
            stop("Atocha 2", INTERURBAN_BUS),
            stop("Atocha 1", EMT_BUS),
            stop("Atocha 3", EMT_BUS),
            stop("Madrid-Atocha", CERCANIAS),
            stop("Sol", METRO),
        )

        val results = StopSearchIndex(stops).search("atocha", limitPerMode = 1)

        assertEquals(listOf(CERCANIAS, EMT_BUS, INTERURBAN_BUS), results.keys.toList())
        assertEquals(listOf("Atocha 1"), results.getValue(EMT_BUS).map { it.name })
    }

    @Test
    fun `there can be no results`() {
        val stops = listOf(stop("Sol"), stop("..."))

        assertEquals(emptyList<String>(), search("Atocha", stops))
        assertEquals(emptyList<String>(), search("", stops))
        assertEquals(emptyList<String>(), search(" - . ", stops))
        assertEquals(emptyList<String>(), search("Sol", emptyList()))
    }

    private fun search(query: String, stops: List<Stop>): List<String> =
        StopSearchIndex(stops).search(query, limitPerMode = 10).values.flatten().map { it.name }

    private fun stop(name: String, mode: TransportMode = EMT_BUS, description: String? = null) = Stop(
        mode = mode,
        id = name,
        code = null,
        name = name,
        description = description,
        latitude = 40.4,
        longitude = -3.7,
        isWheelchairAccessible = null,
    )
}
