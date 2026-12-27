package com.vxmad.transport.transit.kit

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.vxmad.transport.core.data.settings.ThemeChoice
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** Behind the buttons of old versions of Android. The colours are those of [enableEdgeToEdge]. */
private val lightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val darkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/** The theme of an activity with the [choice] of the user. The icons of the system bars follow it. */
@Composable
fun AppTheme(choice: ThemeChoice, content: @Composable () -> Unit) {
    val isDark = when (choice) {
        ThemeChoice.SYSTEM -> isSystemInDarkTheme()
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    }
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, isDark) {
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark },
            navigationBarStyle = SystemBarStyle.auto(lightScrim, darkScrim) { isDark },
        )
        onDispose {}
    }
    TransporteMadridTheme(darkTheme = isDark, content = content)
}
