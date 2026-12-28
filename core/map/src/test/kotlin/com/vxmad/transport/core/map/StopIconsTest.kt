package com.vxmad.transport.core.map

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.get
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.DarkModeColors
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "xxhdpi")
class StopIconsTest {
    private val icons = with(DarkModeColors) {
        val modes = mapOf(
            TransportMode.METRO to metro,
            TransportMode.CERCANIAS to cercanias,
            TransportMode.EMT_BUS to emtBus,
            TransportMode.INTERURBAN_BUS to interurbanBus,
        )
        stopIcons(RuntimeEnvironment.getApplication(), MapColours(modes, mixed = few))
    }

    @Test
    fun `every mode has an icon`() {
        assertEquals(TransportMode.entries.map { "$STOP_ICON_PREFIX${it.ordinal}" }.toSet(), icons.keys)
    }

    @Test
    fun `a Metro station has the logo of Metro, with its own shape and colours`() {
        val icon = icon(TransportMode.METRO)

        assertEquals(78 to 47, icon.width to icon.height)
        assertEquals(Color.TRANSPARENT, icon[0, 0])
        assertEquals(METRO_RED, icon[8, 23])
        assertEquals(METRO_BLUE, icon[22, 18])
    }

    @Test
    fun `a Cercanias station has the logo of Cercanias, with its own colours`() {
        val icon = icon(TransportMode.CERCANIAS)

        assertEquals(72 to 72, icon.width to icon.height)
        assertEquals(Color.TRANSPARENT, icon[0, 0])
        assertEquals("the centre", CERCANIAS_RED, icon[36, 36])
        assertEquals("the ring, on the right", Color.WHITE, icon[54, 36])
        assertEquals("the gap of the ring", CERCANIAS_RED, icon[18, 30])
    }

    private fun icon(mode: TransportMode): Bitmap = icons.getValue("$STOP_ICON_PREFIX${mode.ordinal}")

    private companion object {
        val METRO_RED = Color.rgb(0xE8, 0x11, 0x2D)
        val METRO_BLUE = Color.rgb(0x00, 0x38, 0xA8)
        val CERCANIAS_RED = Color.rgb(0xEF, 0x2C, 0x30)
    }
}
