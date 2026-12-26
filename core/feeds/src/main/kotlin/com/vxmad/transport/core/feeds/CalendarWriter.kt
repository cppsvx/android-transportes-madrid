package com.vxmad.transport.core.feeds

import com.vxmad.transport.core.network.gtfs.GtfsCalendar
import com.vxmad.transport.core.network.gtfs.GtfsCalendarDate
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** The bit of a day in [ServiceEntity.daysOfWeek]. */
val DayOfWeek.bit get() = 1 shl ordinal

/**
 * Writes the services, which say on which days the trips run. See
 * [TransitFeed.addedServicesReplaceOthers].
 */
internal class CalendarWriter(
    keys: SnapshotKeys,
    rows: SnapshotRows,
    private val addedServicesReplaceOthers: Boolean,
) {
    private val serviceKeys = KeyMap(keys.counter())
    private val services = Batch(rows::insertServices)
    private val exceptions = Batch(rows::insertServiceExceptions)

    /** Services in use that `calendar.txt` does not have. They run only on the days of `calendar_dates.txt`. */
    private val servicesWithoutCalendar = HashSet<String>()
    private val exceptionDays = HashSet<Pair<String, LocalDate>>()
    private val calendars = mutableListOf<GtfsCalendar>()
    private val daysWithAddedService = HashSet<LocalDate>()

    /** The first and last days when a service can run, or null if there are none. */
    var days: TimetableDays? = null
        private set

    /** Call it before giving the calendar of the service. */
    fun keyOf(serviceId: String): Long {
        servicesWithoutCalendar += serviceId
        return serviceKeys[serviceId]
    }

    fun add(calendar: GtfsCalendar) {
        servicesWithoutCalendar -= calendar.serviceId
        calendars += calendar
        services.add(
            ServiceEntity(
                key = serviceKeys[calendar.serviceId],
                daysOfWeek = calendar.daysOfWeek.sumOf { it.bit },
                firstDay = calendar.firstDay.toEpochDays(),
                lastDay = calendar.lastDay.toEpochDays(),
            ),
        )
        extendTo(calendar.firstDay)
        extendTo(calendar.lastDay)
    }

    fun add(date: GtfsCalendarDate) {
        // If a day is repeated, the first one counts.
        if (!exceptionDays.add(date.serviceId to date.date)) return
        val serviceKey = serviceKeys[date.serviceId]
        exceptions.add(ServiceExceptionEntity(serviceKey, date.date.toEpochDays(), date.isAdded))
        if (date.isAdded) {
            daysWithAddedService += date.date
            extendTo(date.date)
        }
    }

    /** Those that the feed already removes, or adds, stay as they are. */
    private fun removeReplacedServices() {
        daysWithAddedService.forEach { day ->
            calendars.filter { day.dayOfWeek in it.daysOfWeek && day in it.firstDay..it.lastDay }
                .forEach { add(GtfsCalendarDate(it.serviceId, day, isAdded = false)) }
        }
    }

    private fun extendTo(day: LocalDate) {
        val known = days ?: TimetableDays(day, day)
        days = TimetableDays(minOf(known.first, day), maxOf(known.last, day))
    }

    fun finish() {
        if (addedServicesReplaceOthers) removeReplacedServices()
        servicesWithoutCalendar.forEach { id ->
            services.add(ServiceEntity(serviceKeys[id], daysOfWeek = 0, firstDay = 0, lastDay = 0))
        }
        services.flush()
        exceptions.flush()
    }
}
