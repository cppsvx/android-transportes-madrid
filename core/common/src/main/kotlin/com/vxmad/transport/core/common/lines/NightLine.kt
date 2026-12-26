package com.vxmad.transport.core.common.lines

/** Some night lines start before midnight, and their last trips start after sunrise. */
private val daytime = 8..21

/** The lines of the day also start very early or finish very late, but never at these hours only. */
private val deepNight = 0..4

/**
 * Whether a line runs only at night. No feed says it. [startHours] are the hours, from 0 to 23, when
 * its trips start on any day.
 */
fun isNightLine(startHours: Collection<Int>): Boolean =
    startHours.none { it in daytime } && startHours.any { it in deepNight }
