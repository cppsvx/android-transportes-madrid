package com.vxmad.transport.core.network.parking

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.parking.FreeSpaces
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.time.Instant

/** The files are shortened copies of the real answers of 2026-12-27. */
class ParkingClientTest {
    private val requests = mutableListOf<Pair<String, String>>()

    @Test
    fun `one request gives all the car parks, and the free spaces of those that say them`() {
        val listed = client(resource("list.xml")).list()

        val recuerdo = ListedCarPark(
            id = "5",
            name = "Nuestra Señora del Recuerdo",
            address = "Calle Perez de Victoria",
            place = GeoPoint(40.472181, -3.67916),
            freeSpaces = FreeSpaces(427, Instant.parse("2026-12-27T15:34:36Z")),
        )
        assertEquals(listOf("3", "5", "15"), listed.map { it.id })
        assertEquals(recuerdo, listed[1])
        // Unknown is not the same as full.
        assertEquals(listOf(null, 427, 0), listed.map { it.freeSpaces?.count })
        assertEquals(null, listed[2].address)
        assertEquals("http://tempuri.org/iInfoParking/GetListParking", requests.single().first)
    }

    @Test
    fun `reads the rates of a car park`() {
        val rates = client(resource("detail.xml")).rates("15", LocalDateTime(2026, 12, 27, 16, 40))

        val expected = listOf(
            ParkingRate(0, 30, price("0.0409"), RateUnit.PER_MINUTE),
            ParkingRate(31, 90, price("0.0366"), RateUnit.PER_MINUTE),
            ParkingRate(91, 660, price("0.0489"), RateUnit.PER_MINUTE),
            ParkingRate(661, 1440, price("31.25"), RateUnit.TOTAL),
        )
        assertEquals(expected, rates)
        val (action, envelope) = requests.single()
        assertEquals("http://tempuri.org/iInfoParking/GetDetailParking", action)
        assertTrue(envelope, "<d:date>2026-12-27T16:40:00</d:date><d:family>001</d:family><d:id>15</d:id>" in envelope)
    }

    @Test
    fun `a rate of zero is one that nobody has filled in`() {
        val text = resource("detail.xml").replace("0.0409", "0.0000")

        assertEquals(listOf(31, 91, 661), client(text).rates("15", noon).map { it.fromMinute })
    }

    @Test
    fun `a price of a euro or more is never that of a minute, whatever it says`() {
        val text = resource("detail.xml").replace("Máximo", "Minutos")

        assertEquals(RateUnit.TOTAL, client(text).rates("15", noon).last().unit)
    }

    @Test
    fun `what is not the expected document is a failure`() {
        listOf("", "<html><body>Access Denied</body></html>", "<!DOCTYPE a><a/>").forEach { text ->
            assertThrows(text, IOException::class.java) { client(text).list() }
        }
    }

    private val noon = LocalDateTime(2026, 12, 27, 12, 0)

    private fun client(answer: String) = ParkingClient { _, action, envelope ->
        requests += action to envelope
        answer
    }

    private fun price(text: String) = Money.parse(text)!!

    private fun resource(name: String) = checkNotNull(javaClass.getResource("/parking/$name")).readText()
}
