package com.vxmad.transport.core.common.lines

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightLineTest {
    @Test
    fun `a line that runs from the evening to the morning is of the night`() {
        // N1 of EMT, from 23:30 to 07:00.
        assertTrue(isNightLine(listOf(23, 0, 1, 2, 3, 4, 5, 6, 7)))
    }

    @Test
    fun `a line of the day that finishes after midnight is not`() {
        assertFalse(isNightLine((5..23) + 0))
    }

    @Test
    fun `a line with a few trips early in the morning is not`() {
        assertFalse(isNightLine(listOf(5, 6, 7)))
        assertFalse(isNightLine(emptyList()))
    }
}
