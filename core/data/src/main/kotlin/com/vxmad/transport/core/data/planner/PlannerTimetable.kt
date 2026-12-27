package com.vxmad.transport.core.data.planner

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.OpeningHours
import com.vxmad.transport.core.common.planner.TransitNetwork
import com.vxmad.transport.core.common.planner.TripRuns
import com.vxmad.transport.core.feeds.bit
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.network.gtfs.gtfsOrigin
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Metro opens every day from 6:00 to 1:30, except on some holidays, which the app does not know. */
private val opening = LocalTime(6, 0)
private val closing = LocalTime(1, 30)

/** The timetables of every mode, ready to look for journeys. */
internal class PlannerTimetable(
    /** The snapshot of each mode that it has. */
    val snapshots: Map<TransportMode, Long>,
    val network: TransitNetwork,
    /** The keys of the stops of [network]. */
    val stopKeys: LongArray,
    /** The key of the first stop of each pattern of [network]. Those of the others go after it, in order. */
    val firstCallKeys: LongArray,
    /** The keys of the trips that stand for the lines of [TransitNetwork.untimedPatterns]. */
    val untimedTripKeys: LongArray,
    val trips: TripTable,
) {
    /**
     * The trips that run at some time from [from] to [until], on any service day. Their times are in
     * seconds from [origin].
     */
    fun runsBetween(from: Instant, until: Instant, origin: Instant): RunsInPeriod {
        val period = from.secondsFrom(origin)..until.secondsFrom(origin)
        // A trip that started yesterday can still be running after midnight.
        val days = daysBetween(from, until)
        val runs = RunsBuilder()
        days.forEachIndexed { dayIndex, day ->
            val dayStart = day.gtfsOrigin(madridTimeZone).secondsFrom(origin)
            val isRunning = BooleanArray(trips.services.size) { trips.services[it].runsOn(day) }
            for (trip in trips.keys.indices) {
                val start = dayStart + trips.starts[trip]
                val isInTime = start <= period.last &&
                    start + network.patterns[trips.patterns[trip]].arrivals.last() >= period.first
                if (isInTime && isRunning[trips.serviceOf[trip]]) runs.add(trip, dayIndex, start)
            }
        }
        return runs.build(days, trips)
    }

    fun openingHours(from: Instant, until: Instant, origin: Instant) = OpeningHours(
        daysBetween(from, until).map { day ->
            val opens = day.atTime(opening).toInstant(madridTimeZone)
            val closes = day.plus(1, DateTimeUnit.DAY).atTime(closing).toInstant(madridTimeZone)
            opens.secondsFrom(origin)..closes.secondsFrom(origin)
        },
    )

    private fun daysBetween(from: Instant, until: Instant): List<LocalDate> {
        val first = from.toLocalDateTime(madridTimeZone).date.minus(1, DateTimeUnit.DAY)
        val last = until.toLocalDateTime(madridTimeZone).date
        return generateSequence(first) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= last }.toList()
    }

    private fun Instant.secondsFrom(origin: Instant) = (this - origin).inWholeSeconds.toInt()
}

/** Every trip with a timetable, on any day. They are arrays because there are more than 100,000. */
internal class TripTable(
    val keys: LongArray,
    /** Positions in [TransitNetwork.patterns]. */
    val patterns: IntArray,
    /** Positions in [services]. */
    val serviceOf: IntArray,
    /** From the start of the service day. */
    val starts: IntArray,
    val services: List<ServiceCalendar>,
)

/** The days when a service runs. */
internal class ServiceCalendar(
    private val daysOfWeek: Int,
    private val days: LongRange,
    private val exceptions: Map<Long, Boolean>,
) {
    fun runsOn(day: LocalDate): Boolean {
        val number = day.toEpochDays()
        return exceptions[number] ?: (number in days && daysOfWeek and day.dayOfWeek.bit != 0)
    }
}

/** Some trips on their days. */
internal class RunsInPeriod(
    val runs: TripRuns,
    private val trips: IntArray,
    private val dayOfRun: IntArray,
    private val days: List<LocalDate>,
    private val table: TripTable,
) {
    fun tripKey(run: Int): Long = table.keys[trips[run]]

    /** A position in [TransitNetwork.patterns]. */
    fun pattern(run: Int): Int = table.patterns[trips[run]]

    fun serviceDay(run: Int): LocalDate = days[dayOfRun[run]]
}

private class RunsBuilder {
    private val trips = IntList()
    private val days = IntList()
    private val starts = IntList()

    fun add(trip: Int, day: Int, start: Int) {
        trips.add(trip)
        days.add(day)
        starts.add(start)
    }

    fun build(allDays: List<LocalDate>, table: TripTable): RunsInPeriod {
        val runTrips = trips.toArray()
        return RunsInPeriod(
            runs = TripRuns(IntArray(runTrips.size) { table.patterns[runTrips[it]] }, starts.toArray()),
            trips = runTrips,
            dayOfRun = days.toArray(),
            days = allDays,
            table = table,
        )
    }
}

/** Numbers without an object for each one. */
internal class IntList {
    private var values = IntArray(1024)
    private var size = 0

    fun add(value: Int) {
        if (size == values.size) values = values.copyOf(size * 2)
        values[size++] = value
    }

    fun toArray(): IntArray = values.copyOf(size)
}
