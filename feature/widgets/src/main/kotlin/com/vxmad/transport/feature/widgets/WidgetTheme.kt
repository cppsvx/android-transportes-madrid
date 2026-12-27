package com.vxmad.transport.feature.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import com.vxmad.transport.core.designsystem.theme.DarkColorScheme
import com.vxmad.transport.core.designsystem.theme.LightColorScheme

/** Those of the app. The launcher chooses between light and dark. */
internal val widgetColours = ColorProviders(light = LightColorScheme, dark = DarkColorScheme)

/** The letter is that of the phone: a widget cannot use the one of the app. */
internal object WidgetText {
    val title: TextStyle
        @Composable get() = TextStyle(GlanceTheme.colors.onSurface, 14.sp, FontWeight.Bold)

    val body: TextStyle
        @Composable get() = TextStyle(GlanceTheme.colors.onSurface, 13.sp)

    val time: TextStyle
        @Composable get() = TextStyle(GlanceTheme.colors.onSurface, 14.sp, FontWeight.Medium)

    val sign: TextStyle
        @Composable get() = TextStyle(GlanceTheme.colors.onSurface, 12.sp, FontWeight.Bold)

    val small: TextStyle
        @Composable get() = TextStyle(GlanceTheme.colors.onSurfaceVariant, 10.sp)
}
