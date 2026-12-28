package com.vxmad.transport.core.common.departures

import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Later departures show their time: "in 134 minutes" helps nobody. */
private val maxCountdown = 1.hours

/** There is still time to go to the platform. */
const val MILESTONE_MINUTES = 5

/** How to say when something leaves. */
sealed interface Countdown {
    /** In less than a minute. */
    data object Now : Countdown

    /** Whole minutes that are left, from 1 to 59. */
    data class Minutes(val minutes: Int) : Countdown

    /** The time on the clocks of the stop. */
    data class At(val time: LocalTime) : Countdown
}

/** When TalkBack says a countdown without being asked. Each minute would be a phone that never stops talking. */
val Countdown.isMilestone: Boolean
    get() = this == Countdown.Now || this == Countdown.Minutes(MILESTONE_MINUTES)

/**
 * How long until [time]. It rounds down: a passenger who arrives a minute early loses less than one
 * who arrives a minute late. [timeZone] is the one of the stop, which can differ from the phone's.
 */
fun countdown(time: Instant, now: Instant, timeZone: TimeZone): Countdown {
    val left = time - now
    return when {
        left < 1.minutes -> Countdown.Now
        left < maxCountdown -> Countdown.Minutes(left.inWholeMinutes.toInt())
        else -> Countdown.At(clockTime(time, timeZone))
    }
}

/** Without seconds, as in a timetable. */
fun clockTime(time: Instant, timeZone: TimeZone): LocalTime =
    time.toLocalDateTime(timeZone).time.let { LocalTime(it.hour, it.minute) }
