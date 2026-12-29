package com.vxmad.transport.transit.kit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What WCAG asks for in small text. */
private const val MIN_CONTRAST = 4.5f

class MetroLineColoursTest {
    private val lines = (1..12).map { "$it" } + listOf("R", "ML1", "ML2", "ML3")

    @Test
    fun `each line has its own colour`() {
        assertEquals(lines.size, lines.map { accent(it)?.container }.filterNotNull().distinct().size)
    }

    @Test
    fun `the name of every line can be read on its colour`() {
        lines.forEach { line ->
            val accent = checkNotNull(accent(line))
            val (dark, light) = listOf(accent.content, accent.container).map { it.luminance() }.sorted()
            val contrast = (light + 0.05f) / (dark + 0.05f)
            assertTrue("Line $line: $contrast", contrast >= MIN_CONTRAST)
        }
    }

    @Test
    fun `R is white with a blue border`() {
        val accent = checkNotNull(accent("R"))
        assertEquals(Color.White, accent.container)
        assertEquals(accent.content, accent.border)
    }

    @Test
    fun `an unknown line has no colour`() = assertNull(accent("13"))

    private fun accent(line: String) = metroLineAccent(line, outline = Color.Gray)
}
