package com.vxmad.transport.core.common.departures

import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class CountdownTest {
    private val madrid = TimeZone.of("Europe/Madrid")
    private val now = Instant.parse("2026-12-24T11:00:00Z")

    @Test
    fun `counts whole minutes, rounding down`() {
        assertEquals(Countdown.Now, countdown(now, now, madrid))
        assertEquals(Countdown.Now, countdown(now + 59.seconds, now, madrid))
        assertEquals(Countdown.Minutes(1), countdown(now + 1.minutes, now, madrid))
        assertEquals(Countdown.Minutes(3), countdown(now + 3.minutes + 59.seconds, now, madrid))
        assertEquals(Countdown.Minutes(59), countdown(now + 1.hours - 1.seconds, now, madrid))
    }

    @Test
    fun `from an hour on it is the time in Madrid, whatever the zone of the phone`() {
        assertEquals(Countdown.At(LocalTime(13, 0)), countdown(now + 1.hours, now, madrid))
        assertEquals(Countdown.At(LocalTime(0, 30)), countdown(now + 12.hours + 30.minutes + 40.seconds, now, madrid))
    }

    @Test
    fun `it is worth interrupting only for five minutes and for now`() {
        val minutes = (0..59).filter { countdown(now + it.minutes, now, madrid).isMilestone }

        assertEquals(listOf(0, 5), minutes)
        assertFalse(countdown(now + 1.hours, now, madrid).isMilestone)
    }

    @Test
    fun `the countdown is right across midnight`() {
        val beforeMidnight = Instant.parse("2026-12-24T22:58:00Z")

        assertEquals(Countdown.Minutes(8), countdown(beforeMidnight + 8.minutes, beforeMidnight, madrid))
    }

    @Test
    fun `the clocks go forward at 2 on the last Sunday of March`() {
        // 01:50 in winter time. 20 minutes later it is 03:10.
        val before = Instant.parse("2027-03-28T00:50:00Z")

        assertEquals(Countdown.Minutes(20), countdown(before + 20.minutes, before, madrid))
        assertEquals(LocalTime(3, 10), clockTime(before + 20.minutes, madrid))
        assertEquals(Countdown.At(LocalTime(3, 50)), countdown(before + 1.hours, before, madrid))
    }

    @Test
    fun `the clocks go back at 3 on the last Sunday of October`() {
        // 02:50 in summer time. 20 minutes later it is 02:10.
        val before = Instant.parse("2027-10-31T00:50:00Z")

        assertEquals(Countdown.Minutes(20), countdown(before + 20.minutes, before, madrid))
        assertEquals(LocalTime(2, 10), clockTime(before + 20.minutes, madrid))
        assertEquals(Countdown.At(LocalTime(2, 50)), countdown(before + 1.hours, before, madrid))
    }
}
