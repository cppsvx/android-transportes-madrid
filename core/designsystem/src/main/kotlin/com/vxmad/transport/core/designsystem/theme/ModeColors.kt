package com.vxmad.transport.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The accent of one transport mode.
 *
 * Always draw [border] around [container], as [ModeSurface] does: Metro is white, so on a light background only the
 * border shows its shape.
 */
@Immutable
data class ModeAccent(val container: Color, val content: Color, val border: Color = container)

/** The accents of the transport modes. They identify each mode, so they do not follow the wallpaper. */
@Immutable
data class ModeColors(
    val metro: ModeAccent,
    val cercanias: ModeAccent,
    val emtBus: ModeAccent,
    val interurbanBus: ModeAccent,
    val bikes: ModeAccent,
    /** For a station that has only some bikes left, or a car park with some spaces. */
    val few: ModeAccent,
    val parking: ModeAccent,
)

/** For what Android draws outside of the theme, as [LightColorScheme]. */
val LightModeColors = ModeColors(
    metro = ModeAccent(container = Color.White, content = Color(0xFF191C20), border = Color(0xFF74777F)),
    cercanias = ModeAccent(container = Color(0xFFC4122F), content = Color.White),
    emtBus = ModeAccent(container = Color(0xFF0B5AA8), content = Color.White),
    interurbanBus = ModeAccent(container = Color(0xFF2E6B1F), content = Color.White),
    bikes = ModeAccent(container = Color(0xFF00696B), content = Color.White),
    few = ModeAccent(container = Color(0xFF8F4E00), content = Color.White),
    parking = ModeAccent(container = Color(0xFF5B4B9A), content = Color.White),
)

/** As [LightModeColors]. */
val DarkModeColors = ModeColors(
    metro = ModeAccent(container = Color.White, content = Color(0xFF191C20)),
    cercanias = ModeAccent(container = Color(0xFFFF8A8A), content = Color(0xFF5C0011)),
    emtBus = ModeAccent(container = Color(0xFF7FB5F5), content = Color(0xFF00315C)),
    interurbanBus = ModeAccent(container = Color(0xFF94D77E), content = Color(0xFF0C3900)),
    bikes = ModeAccent(container = Color(0xFF4FD8DA), content = Color(0xFF003738)),
    few = ModeAccent(container = Color(0xFFFFB870), content = Color(0xFF4A2800)),
    parking = ModeAccent(container = Color(0xFFC9BFFF), content = Color(0xFF2C1D69)),
)

internal val LocalModeColors = staticCompositionLocalOf<ModeColors> {
    error("No ModeColors: wrap the content in TransporteMadridTheme")
}
