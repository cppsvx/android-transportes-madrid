package com.vxmad.transport.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** The theme of the whole app. Read its tokens from [MaterialTheme], [modeColors] and [Spacing]. */
@Composable
fun TransporteMadridTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalModeColors provides if (darkTheme) DarkModeColors else LightModeColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = TransportTypography,
            shapes = TransportShapes,
            content = content,
        )
    }
}

/** The accent colours of the transport modes in the current theme. */
val MaterialTheme.modeColors: ModeColors
    @Composable
    @ReadOnlyComposable
    get() = LocalModeColors.current
