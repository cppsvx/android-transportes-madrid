package com.vxmad.transport.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** The minimum contrasts are those of WCAG 2.2, level AA. */
class ModeColorsTest {
    private val themes = listOf(LightColorScheme to LightModeColors, DarkColorScheme to DarkModeColors)

    @Test
    fun `text on every accent is readable`() {
        forEachAccent { _, accent ->
            assertContrast(minimum = 4.5f, accent.content, accent.container)
        }
    }

    @Test
    fun `every accent stands out from the surfaces of its theme`() {
        forEachAccent { scheme, accent ->
            assertContrast(minimum = 3f, accent.border, scheme.surface)
            assertContrast(minimum = 3f, accent.border, scheme.surfaceContainer)
        }
    }

    private fun forEachAccent(check: (ColorScheme, ModeAccent) -> Unit) {
        themes.forEach { (scheme, colors) ->
            with(colors) {
                listOf(
                    metro,
                    cercanias,
                    emtBus,
                    interurbanBus,
                    bikes,
                    manyBikes,
                    fewBikes,
                    noBikes,
                    few,
                    parking,
                )
            }.forEach { check(scheme, it) }
        }
    }

    private fun assertContrast(minimum: Float, first: Color, second: Color) {
        val (darker, lighter) = listOf(first.luminance(), second.luminance()).sorted()
        val contrast = (lighter + 0.05f) / (darker + 0.05f)

        assertTrue("$first on $second has a contrast of $contrast", contrast >= minimum)
    }
}
