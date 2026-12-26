package com.vxmad.transport.core.common.lines

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Today is Thursday, 24 December 2026. */
class DayTimetableTest {
    private val today = LocalDate(2026, 12, 24)
    private val christmas = LocalDate(2026, 12, 25)
    private val lastDay = LocalDate(2027, 1, 21)
    private val days = daysToCompare(today, lastDay)

    private val weekdays = DayOfWeek.entries.filter { it.isoDayNumber <= 5 }.toSet()

    @Test
    fun `each type of day has its first and last departures and its interval at midday`() {
        val line = line(
            runs(6.hours, 23.hours, every = 10.minutes, service(weekdays)),
            runs(7.hours, 22.hours, every = 30.minutes, service(setOf(DayOfWeek.SATURDAY))),
        )

        val weekday = line.timetable(DayType.WEEKDAY)
        assertEquals(LocalDate(2026, 12, 24), weekday.day)
        assertEquals(6.hours, weekday.first?.time)
        assertEquals(23.hours, weekday.last?.time)
        assertEquals(10.minutes, weekday.middayInterval)

        val saturday = line.timetable(DayType.SATURDAY)
        assertEquals(LocalDate(2026, 12, 26), saturday.day)
        assertEquals(7.hours, saturday.first?.time)
        assertEquals(30.minutes, saturday.middayInterval)

        val sunday = line.timetable(DayType.SUNDAY)
        assertEquals(emptyList<LineDeparture>(), sunday.departures)
        assertNull(sunday.first)
        assertNull(sunday.middayInterval)
    }

    @Test
    fun `a holiday is not a normal weekday, even if it is the first one`() {
        val line = line(
            runs(6.hours, 8.hours, every = 1.hours, service(weekdays, mapOf(christmas to false))),
            runs(9.hours, 9.hours, every = 1.hours, service(emptySet(), mapOf(christmas to true))),
        )

        val weekday = line.typicalTimetable("A", DayType.WEEKDAY, daysToCompare(christmas, lastDay))

        assertEquals(LocalDate(2026, 12, 28), weekday?.day)
        assertEquals(listOf(6.hours, 7.hours, 8.hours), weekday?.departures?.map { it.time })
    }

    @Test
    fun `each day can have its own service, as with Renfe`() {
        val services = days.map { ServiceDays(setOf(it.dayOfWeek), it, it) }

        val weekday = line(services.flatMap { runs(6.hours, 7.hours, every = 1.hours, it) }).timetable(DayType.WEEKDAY)

        assertEquals(listOf(6.hours, 7.hours), weekday.departures.map { it.time })
    }

    @Test
    fun `after midnight the departures go last`() {
        val night = line(runs(23.hours + 30.minutes, 24.hours + 30.minutes, every = 45.minutes, service(weekdays)))

        val last = night.timetable(DayType.WEEKDAY).last
        assertEquals(24.hours + 15.minutes, last?.time)
        assertEquals(LocalTime(0, 15), last?.clockTime)
    }

    @Test
    fun `a departure that is in two routes is there once, and the end of the line has none`() {
        val line = line(
            runs(6.hours, 6.hours, every = 1.hours, service(weekdays)),
            runs(6.hours, 6.hours, every = 1.hours, service(weekdays)),
        )

        assertEquals(listOf(LineDeparture(6.hours, "B")), line.timetable(DayType.WEEKDAY).departures)
        assertEquals(emptyList<LineDeparture>(), line.typicalTimetable("B", DayType.WEEKDAY, days)?.departures)
    }

    @Test
    fun `one departure at midday is not a frequency`() {
        val line = line(runs(9.hours, 15.hours, every = 3.hours, service(weekdays)))

        assertNull(line.timetable(DayType.WEEKDAY).middayInterval)
    }

    @Test
    fun `it compares the next four weeks, or the last ones of a timetable that ends`() {
        assertEquals(today to LocalDate(2027, 1, 20), daysToCompare(today, lastDay = null).ends())
        assertEquals(today to LocalDate(2026, 12, 30), daysToCompare(today, LocalDate(2026, 12, 30)).ends())
        assertEquals(
            LocalDate(2026, 12, 2) to LocalDate(2026, 12, 29),
            daysToCompare(today, LocalDate(2026, 12, 29)).ends(),
        )
        assertEquals(
            LocalDate(2026, 11, 3) to LocalDate(2026, 11, 30),
            daysToCompare(today, LocalDate(2026, 11, 30)).ends(),
        )
    }

    private fun List<LocalDate>.ends() = first() to last()

    private fun LineDirection.timetable(type: DayType) = checkNotNull(typicalTimetable("A", type, days))

    private fun line(vararg trips: List<LineTrip>) = lineDirections(trips.toList().flatten()).single()

    private fun service(daysOfWeek: Set<DayOfWeek>, exceptions: Map<LocalDate, Boolean> = emptyMap()) =
        ServiceDays(daysOfWeek, LocalDate(2026, 12, 1), lastDay, exceptions)

    /** Trips from A to B. */
    private fun runs(first: Duration, last: Duration, every: Duration, days: ServiceDays): List<LineTrip> {
        val pattern = TripPattern(listOf(TripCall("A", 0, isBoardable = true), TripCall("B", 300, isBoardable = false)))
        return generateSequence(first) { it + every }.takeWhile { it <= last }
            .map { LineTrip(pattern, days, directionId = 0, startTime = it.inWholeSeconds.toInt()) }
            .toList()
    }
}
