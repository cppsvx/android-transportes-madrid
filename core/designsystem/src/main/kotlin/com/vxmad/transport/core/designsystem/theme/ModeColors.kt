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
    /** For a station with many bikes. With [fewBikes] and [noBikes], they are the colours of a traffic light. */
    val manyBikes: ModeAccent,
    val fewBikes: ModeAccent,
    val noBikes: ModeAccent,
    /** For a car park that has only some spaces left. */
    val few: ModeAccent,
    val parking: ModeAccent,
)

private val TrafficGreen = Color(0xFF4CAF50)
private val TrafficYellow = Color(0xFFFFC107)
private val TrafficRed = Color(0xFFF44336)

/** White cannot be read on the colours of the traffic light. */
private val OnTraffic = Color(0xFF191C20)
private val TrafficBorder = Color(0xFF74777F)

/** For what Android draws outside of the theme, as [LightColorScheme]. */
val LightModeColors = ModeColors(
    metro = ModeAccent(container = Color.White, content = Color(0xFF191C20), border = Color(0xFF74777F)),
    cercanias = ModeAccent(container = Color(0xFFC4122F), content = Color.White),
    emtBus = ModeAccent(container = Color(0xFF0B5AA8), content = Color.White),
    interurbanBus = ModeAccent(container = Color(0xFF2E6B1F), content = Color.White),
    bikes = ModeAccent(container = Color(0xFF00696B), content = Color.White),
    manyBikes = ModeAccent(container = TrafficGreen, content = OnTraffic, border = TrafficBorder),
    fewBikes = ModeAccent(container = TrafficYellow, content = OnTraffic, border = TrafficBorder),
    noBikes = ModeAccent(container = TrafficRed, content = OnTraffic, border = TrafficBorder),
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
    manyBikes = ModeAccent(container = TrafficGreen, content = OnTraffic),
    fewBikes = ModeAccent(container = TrafficYellow, content = OnTraffic),
    noBikes = ModeAccent(container = TrafficRed, content = OnTraffic),
    few = ModeAccent(container = Color(0xFFFFB870), content = Color(0xFF4A2800)),
    parking = ModeAccent(container = Color(0xFFC9BFFF), content = Color(0xFF2C1D69)),
)

internal val LocalModeColors = staticCompositionLocalOf<ModeColors> {
    error("No ModeColors: wrap the content in TransporteMadridTheme")
}
