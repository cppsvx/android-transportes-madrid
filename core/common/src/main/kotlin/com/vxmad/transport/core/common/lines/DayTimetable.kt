package com.vxmad.transport.core.common.lines

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** Enough to have four days of each type, so that a holiday is not taken for a normal day. */
private const val DAYS_TO_COMPARE = 28

/** With fewer days left in the timetable, some type of day can be missing. */
private const val MIN_DAYS_LEFT = 7

private val middayStart = 11.hours
private val middayEnd = 13.hours

/** The days that the operators plan together. A holiday has often the timetable of a Sunday. */
enum class DayType {
    WEEKDAY,
    SATURDAY,
    SUNDAY,
    ;

    companion object {
        fun of(day: LocalDate): DayType = when (day.dayOfWeek) {
            DayOfWeek.SATURDAY -> SATURDAY
            DayOfWeek.SUNDAY -> SUNDAY
            else -> WEEKDAY
        }
    }
}

data class LineDeparture(
    /** From the start of the service day: after midnight it is more than 24 hours. */
    val time: Duration,
    /** Where the trip ends. */
    val lastStopId: String,
) {
    /** What the clock says then. */
    val clockTime: LocalTime get() = LocalTime((time.inWholeHours % 24).toInt(), (time.inWholeMinutes % 60).toInt())
}

/** What leaves from a stop on one day, in order. */
data class DayTimetable(val day: LocalDate, val departures: List<LineDeparture>) {
    val first: LineDeparture? get() = departures.firstOrNull()
    val last: LineDeparture? get() = departures.lastOrNull()

    /** The average time between two departures from 11:00 to 13:00. Null if there are fewer than two. */
    val middayInterval: Duration?
        get() {
            val count = departures.count { it.time >= middayStart && it.time < middayEnd }
            return if (count < 2) null else (middayEnd - middayStart) / count
        }
}

/**
 * The days to look for a [typicalTimetable]: the next four weeks, or the last four of a timetable
 * that ends on [lastDay], if it has ended or is about to.
 */
fun daysToCompare(today: LocalDate, lastDay: LocalDate?): List<LocalDate> {
    val end = today.plus(DAYS_TO_COMPARE - 1, DateTimeUnit.DAY).let { if (lastDay != null) minOf(it, lastDay) else it }
    val hasEveryDay = end >= today.plus(MIN_DAYS_LEFT - 1, DateTimeUnit.DAY)
    val start = if (hasEveryDay) today else end.minus(DAYS_TO_COMPARE - 1, DateTimeUnit.DAY)
    return generateSequence(start) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= end }.toList()
}

/**
 * The timetable of a stop that is repeated the most in the [days] of a [type], with the first of the
 * days that have it. The others can be holidays, or days with extra trips. Null if there are no days
 * of that type. Without departures, the line does not run on those days.
 */
fun LineDirection.typicalTimetable(stopId: String, type: DayType, days: List<LocalDate>): DayTimetable? {
    val boardings = trips.flatMap { it.boardingsAt(stopId) }
    return days.filter { DayType.of(it) == type }
        .map { day -> DayTimetable(day, boardings.filter { it.days.runsOn(day) }.toDepartures()) }
        .groupBy { it.departures }
        .values
        // If it is a tie, a day with service says more than one without it.
        .maxWithOrNull(compareBy({ it.size }, { it.first().departures.isNotEmpty() }))
        ?.first()
}

private class Boarding(val departure: LineDeparture, val days: ServiceDays)

private fun LineTrip.boardingsAt(stopId: String): List<Boarding> =
    pattern.calls.filter { it.stopId == stopId && it.isBoardable }.mapNotNull { call ->
        call.departureOffset?.let { offset ->
            Boarding(LineDeparture((startTime + offset).seconds, pattern.stopIds.last()), days)
        }
    }

/** A train that is in two routes of the line is only one. */
private fun List<Boarding>.toDepartures(): List<LineDeparture> =
    map { it.departure }.distinct().sortedWith(compareBy({ it.time }, { it.lastStopId }))
