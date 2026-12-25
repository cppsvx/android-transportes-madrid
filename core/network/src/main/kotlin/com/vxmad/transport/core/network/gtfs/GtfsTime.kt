package com.vxmad.transport.core.network.gtfs

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val PARTS = 3
private const val MAX_DIGITS = 3
private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60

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
        /** Reads `H:MM:SS` or `HH:MM:SS`. Returns null if [text] is something else. */
        fun parse(text: String): GtfsTime? {
            val parts = text.split(':').mapNotNull(::parseDigits)
            if (parts.size != PARTS || text.count { it == ':' } != PARTS - 1) return null
            val (hours, minutes, seconds) = parts
            return GtfsTime((hours * MINUTES_PER_HOUR + minutes) * SECONDS_PER_MINUTE + seconds)
                .takeIf { minutes < MINUTES_PER_HOUR && seconds < SECONDS_PER_MINUTE }
        }

        /** Unlike `toIntOrNull`, it does not accept signs. */
        private fun parseDigits(text: String): Int? =
            text.takeIf { it.length in 1..MAX_DIGITS && it.all { char -> char in '0'..'9' } }?.toInt()
    }
}

/**
 * The moment that GTFS times count from: 12 hours before noon. It is midnight, except on the two
 * days when the clock changes.
 */
fun LocalDate.gtfsOrigin(zone: TimeZone): Instant = atTime(LocalTime(hour = 12, minute = 0)).toInstant(zone) - 12.hours
