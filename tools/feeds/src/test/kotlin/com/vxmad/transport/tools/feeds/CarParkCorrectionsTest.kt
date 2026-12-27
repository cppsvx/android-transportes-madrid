package com.vxmad.transport.tools.feeds

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.parking.CarParkDetails
import com.vxmad.transport.core.network.parking.ListedCarPark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CarParkCorrectionsTest {
    @Test
    fun `leaves out the old names, and corrects the places and the texts`() {
        val broken = carPark("63", address = "J. \uFFFDlv. Mendiz.")

        val corrected = correctedCarParks(listOf(carPark("11"), carPark("71"), carPark("84"), broken)) { noDetails }

        assertEquals(listOf("71", "84", "63"), corrected.map { it.id })
        assertEquals(listOf("Centro", "Centro", "Moncloa-Aravaca"), corrected.map { it.district })
        assertEquals(GeoPoint(40.415868, -3.706896), corrected[1].place)
        assertEquals("Calle del Marqués de Urquijo", corrected[2].address)
    }

    @Test
    fun `a new car park needs a district before the copy is made`() {
        val error = assertThrows(FeedException::class.java) {
            correctedCarParks(listOf(carPark("999"))) { noDetails }
        }

        assertEquals("write the district of car park 999 (Name 999) in CarParkCorrections.kt", error.message)
    }

    private val noDetails = CarParkDetails(emptyList(), hours = null)

    private fun carPark(id: String, address: String? = null) =
        ListedCarPark(id, "Name $id", address, GeoPoint(40.0, -3.0), freeSpaces = null)
}
