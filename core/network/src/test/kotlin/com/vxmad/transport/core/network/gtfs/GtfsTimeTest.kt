package com.vxmad.transport.core.network.gtfs

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Instant

class GtfsTimeTest {
    private val madrid = TimeZone.of("Europe/Madrid")

    @Test
    fun `reads times with one or two digits in the hour, also after midnight`() {
        assertEquals(GtfsTime(7 * 3600), GtfsTime.parse("7:00:00"))
        assertEquals(GtfsTime(7 * 3600 + 62), GtfsTime.parse("07:01:02"))
        assertEquals(GtfsTime(25 * 3600 + 600), GtfsTime.parse("25:10:00"))
    }

    @Test
    fun `anything else is not a time`() {
        listOf("", "7:00", "7:60:00", "7:00:60", "-1:00:00", "+7:00:00", "a:00:00", "7:00:00:00", "7::00").forEach {
            assertNull(it, GtfsTime.parse(it))
        }
    }

    @Test
    fun `a time after midnight is on the next day`() {
        assertEquals(
            Instant.parse("2026-12-26T00:10:00Z"),
            GtfsTime(25 * 3600 + 600).on(LocalDate(2026, 12, 25), madrid),
        )
    }

    @Test
    fun `the times are right on the days when the clock changes`() {
        val eight = GtfsTime(8 * 3600)

        // 08:00 in Madrid is 06:00 UTC in summer and 07:00 UTC in winter.
        assertEquals(Instant.parse("2027-03-28T06:00:00Z"), eight.on(LocalDate(2027, 3, 28), madrid))
        assertEquals(Instant.parse("2027-10-31T07:00:00Z"), eight.on(LocalDate(2027, 10, 31), madrid))
    }
}
