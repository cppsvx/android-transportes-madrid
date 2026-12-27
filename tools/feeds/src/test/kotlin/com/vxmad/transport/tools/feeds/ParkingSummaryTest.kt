package com.vxmad.transport.tools.feeds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant

class ParkingSummaryTest {
    private val now = Instant.parse("2026-12-27T15:40:00Z")

    @Test
    fun `counts the car parks with free spaces, with recent ones and with rates`() {
        val summary = parkingSummary(
            list = list(parking("5", moment = "2026-12-27T16:34:36.000+01:00"), parking("7", OLD), parking("3")),
            details = listOf(rates("0.0409"), rates("0.0000")),
            now = now,
        )

        assertEquals(
            "3 car parks, 2 give free spaces, 1 of them from the last hour; 1 of the 2 asked give rates",
            summary,
        )
    }

    @Test
    fun `without recent free spaces the service does not work`() {
        val error = assertThrows(FeedException::class.java) {
            parkingSummary(list(parking("7", OLD)), listOf(rates("0.0409")), now)
        }
        assertEquals("1 car parks, none with recent occupancy", error.message)
    }

    @Test
    fun `without rates the service does not work`() {
        val live = list(parking("5", moment = "2026-12-27T16:34:36.000+01:00"))

        val error = assertThrows(FeedException::class.java) { parkingSummary(live, listOf(rates()), now) }

        assertEquals("none of the 1 car parks asked gives rates", error.message)
    }

    private fun list(vararg parkings: String) =
        "<r xmlns:p='urn:p'>${parkings.joinToString("")}</r>".toXml()

    private fun parking(id: String, moment: String? = null): String {
        val occupation = moment?.let { "<p:occupation><p:free>4</p:free><p:moment>$it</p:moment></p:occupation>" }
        return "<p:lstParking><p:id>$id</p:id>${occupation.orEmpty()}</p:lstParking>"
    }

    private fun rates(vararg prices: String) =
        "<r xmlns:p='urn:p'>${prices.joinToString("") { "<p:rate>$it</p:rate>" }}</r>".toXml()

    private companion object {
        const val OLD = "2026-12-26T16:34:36.000+01:00"
    }
}
