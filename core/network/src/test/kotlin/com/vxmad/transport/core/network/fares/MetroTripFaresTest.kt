package com.vxmad.transport.core.network.fares

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The stations have the identifiers of CRTM, as in the app. */
class MetroTripFaresTest {
    private val metro = faresOfTheApp().metro

    @Test
    fun `a trip between two zones needs the combined ticket`() {
        listOf(
            CUATRO_VIENTOS to PUERTA_DEL_SUR,
            LAS_TABLAS to LA_GRANJA,
            ESTADIO_METROPOLITANO to HOSPITAL_DEL_HENARES,
            SOL to ARGANDA_DEL_REY,
            GETAFE_CENTRAL to HOSPITAL_INFANTA_SOFIA,
        ).forEach { (origin, destination) ->
            assertTickets(origin, destination, "metro_combined", "metro_combined_ten")
        }
    }

    @Test
    fun `a trip inside the zone A needs its single ticket, or the one that also is for the bus`() {
        assertTickets(SOL, CUATRO_VIENTOS, "metro_a", "metrobus")
        assertTickets(LAS_TABLAS, ESTADIO_METROPOLITANO, "metro_a", "metrobus")
    }

    @Test
    fun `each network out of the zone A has its own tickets`() {
        assertTickets(LA_GRANJA, HOSPITAL_INFANTA_SOFIA, "metro_sector", "metro_sector_ten")
        assertTickets(BARRIO_DEL_PUERTO, HOSPITAL_DEL_HENARES, "metro_sector", "metro_sector_ten")
        assertTickets(JOAQUIN_VILUMBRALES, GETAFE_CENTRAL, "metro_sector", "metro_sector_ten")
        assertTickets(PUERTA_DEL_SUR, EL_CASAR, "metro_sector", "metro_sector_ten")
        assertTickets(RIVAS_FUTURA, ARGANDA_DEL_REY, "metro_tfm", "metro_tfm_ten")
    }

    @Test
    fun `Puerta de Arganda is in the zone A and in TFM`() {
        assertTickets(PUERTA_DE_ARGANDA, SOL, "metro_a", "metrobus")
        assertTickets(PUERTA_DE_ARGANDA, ARGANDA_DEL_REY, "metro_tfm", "metro_tfm_ten")
    }

    @Test
    fun `the light metro ML1 is in the zone A, and ML2 and ML3 have their own tickets`() {
        assertTickets(FUENTE_DE_LA_MORA, SOL, "metro_a", "metrobus")
        assertTickets(COLONIA_JARDIN, SOL, "metro_a", "metrobus")
        assertTickets(COLONIA_JARDIN, ESTACION_DE_ARAVACA, "metro_west", "metro_west_ten")
        assertTickets(COLONIA_JARDIN, PUERTA_DE_BOADILLA, "metro_west", "metro_west_ten")
        assertTickets(SOL, PUERTA_DE_BOADILLA, "metro_combined", "metro_combined_ten")
    }

    @Test
    fun `the trains between La Fortuna and the rest of MetroSur go through the zone A`() {
        assertTickets(LA_FORTUNA, GETAFE_CENTRAL, "metro_combined", "metro_combined_ten")
    }

    @Test
    fun `only the airport has a supplement`() {
        assertEquals("airport", metro.faresOf(SOL, AIRPORT_T4)?.supplement?.id)
        assertEquals("airport", metro.faresOf(AIRPORT_T1, GETAFE_CENTRAL)?.supplement?.id)
        assertNull(metro.faresOf(SOL, LA_GRANJA)?.supplement)
    }

    @Test
    fun `nobody pays to go to the same station`() = assertNull(metro.faresOf(SOL, SOL))

    private fun assertTickets(origin: String, destination: String, vararg tickets: String) {
        val expected = tickets.toList()
        assertEquals("$origin-$destination", expected, metro.faresOf(origin, destination)?.tickets?.map { it.id })
        assertEquals("$destination-$origin", expected, metro.faresOf(destination, origin)?.tickets?.map { it.id })
    }

    private companion object {
        const val SOL = "4_12"
        const val AIRPORT_T1 = "4_159"
        const val PUERTA_DE_ARGANDA = "4_182"
        const val ARGANDA_DEL_REY = "4_186"
        const val CUATRO_VIENTOS = "4_203"
        const val JOAQUIN_VILUMBRALES = "4_204"
        const val PUERTA_DEL_SUR = "4_205"
        const val GETAFE_CENTRAL = "4_226"
        const val EL_CASAR = "4_228"
        const val LAS_TABLAS = "4_276"
        const val LA_GRANJA = "4_278"
        const val HOSPITAL_INFANTA_SOFIA = "4_284"
        const val AIRPORT_T4 = "4_285"
        const val ESTADIO_METROPOLITANO = "4_286"
        const val BARRIO_DEL_PUERTO = "4_287"
        const val HOSPITAL_DEL_HENARES = "4_296"
        const val RIVAS_FUTURA = "4_300"
        const val LA_FORTUNA = "4_305"
        const val COLONIA_JARDIN = "4_202"
        const val FUENTE_DE_LA_MORA = "10_2"
        const val ESTACION_DE_ARAVACA = "10_23"
        const val PUERTA_DE_BOADILLA = "10_38"
    }
}
