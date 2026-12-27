package com.vxmad.transport.feature.planner.journey

import com.vxmad.transport.feature.planner.previewTime
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LeaveHintTest {
    private val start = previewTime
    private val end = start + 30.minutes

    @Test
    fun `it counts the minutes of the last hour`() {
        assertEquals(LeaveHint.Later, hintAt(start - 61.minutes))
        assertEquals(LeaveHint.In(60), hintAt(start - 60.minutes))
        assertEquals(LeaveHint.In(1), hintAt(start - 1.seconds))
    }

    @Test
    fun `it is now until the user is late`() {
        assertEquals(LeaveHint.Now, hintAt(start))
        assertEquals(LeaveHint.Now, hintAt(start + 119.seconds))
        assertEquals(LeaveHint.Started, hintAt(start + 2.minutes))
    }

    @Test
    fun `at the end it has finished`() {
        assertEquals(LeaveHint.Started, hintAt(end - 1.seconds))
        assertEquals(LeaveHint.Finished, hintAt(end))
    }

    private fun hintAt(now: Instant) = leaveHint(start, end, now)
}
