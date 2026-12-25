package com.vxmad.transport.core.network.gtfs

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val MAX_HOUR_DIGITS = 3

/** The length of `:MM:SS`, and of `:SS`. */
private const val MINUTES_AND_SECONDS = 6
private const val ONLY_SECONDS = 3
private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60
private const val DECIMAL = 10

/**
 * A time of a service day. It goes past 24:00:00 for trips that end after midnight: `25:10:00` on
 * Friday is 01:10 on Saturday.
 */
@JvmInline
value class GtfsTime(val seconds: Int) : Comparable<GtfsTime> {
    /** The real moment of this time on [serviceDay], also on the days when the clock changes. */
    fun on(serviceDay: LocalDate, zone: TimeZone): Instant = serviceDay.gtfsOrigin(zone) + seconds.seconds

    override fun compareTo(other: GtfsTime): Int = seconds.compareTo(other.seconds)

    companion object {
        /**
         * Reads `H:MM:SS` or `HH:MM:SS`. Returns null if [text] is something else.
         *
         * A feed has millions of times, so it does not create any object.
         */
        fun parse(text: String): GtfsTime? {
            val hoursEnd = text.length - MINUTES_AND_SECONDS
            val minutesEnd = text.length - ONLY_SECONDS
            if (hoursEnd !in 1..MAX_HOUR_DIGITS || text[hoursEnd] != ':' || text[minutesEnd] != ':') return null
            val hours = parseDigits(text, 0, hoursEnd)
            val minutes = parseDigits(text, hoursEnd + 1, minutesEnd)
            val seconds = parseDigits(text, minutesEnd + 1, text.length)
            val isValid = hours >= 0 && minutes in 0 until MINUTES_PER_HOUR && seconds in 0 until SECONDS_PER_MINUTE
            return if (isValid) GtfsTime((hours * MINUTES_PER_HOUR + minutes) * SECONDS_PER_MINUTE + seconds) else null
        }

        /** Returns -1 if there is something that is not a digit. */
        private fun parseDigits(text: String, start: Int, end: Int): Int {
            var number = 0
            for (index in start until end) {
                val char = text[index]
                if (char !in '0'..'9') return -1
                number = number * DECIMAL + (char - '0')
            }
            return number
        }
    }
}

/**
 * The moment that GTFS times count from: 12 hours before noon. It is midnight, except on the two
 * days when the clock changes.
 */
fun LocalDate.gtfsOrigin(zone: TimeZone): Instant = atTime(LocalTime(hour = 12, minute = 0)).toInstant(zone) - 12.hours
