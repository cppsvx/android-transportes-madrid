package com.vxmad.transport.core.common.lines

import org.junit.Assert.assertEquals
import org.junit.Test

class LineNameOrderTest {
    @Test
    fun `the lines of Cercanías are in the order of their numbers`() {
        val lines = listOf("C1", "C2", "C2c", "C3", "C4", "C4a", "C4b", "C5", "C7", "C8a", "C8b", "C9", "C10")

        assertEquals(lines, lines.sorted().sortedWith(lineNameOrder))
        assertEquals(lines, lines.reversed().sortedWith(lineNameOrder))
    }

    @Test
    fun `numbers go before letters`() {
        assertEquals(listOf("1", "2", "12", "R"), listOf("R", "12", "2", "1").sortedWith(lineNameOrder))
    }
}
