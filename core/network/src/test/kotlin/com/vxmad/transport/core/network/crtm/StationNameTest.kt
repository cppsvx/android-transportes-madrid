package com.vxmad.transport.core.network.crtm

import org.junit.Assert.assertEquals
import org.junit.Test

class StationNameTest {
    @Test
    fun `writes the names of CRTM as people do`() {
        mapOf(
            "SOL" to "Sol",
            "PLAZA DE ESPAÑA" to "Plaza de España",
            "LAS ROSAS" to "Las Rosas",
            "ALONSO DE MENDOZA" to "Alonso de Mendoza",
            "PIO XII" to "Pio XII",
            "ALFONSO XIII" to "Alfonso XIII",
            "O'DONNELL" to "O'Donnell",
            "AEROPUERTO T1-T2-T3" to "Aeropuerto T1-T2-T3",
            "AEROPUERTO T-4" to "Aeropuerto T-4",
            "ARGÜELLES " to "Argüelles",
        ).forEach { (capitals, name) -> assertEquals(name, stationName(capitals)) }
    }
}
