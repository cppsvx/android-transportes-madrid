package com.vxmad.transport.feature.bikes

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.designsystem.theme.modeColors

@ThemePreviews
@Composable
private fun BikesThemePreview() {
    TransporteMadridTheme {
        Surface {
            ModeSurface(MaterialTheme.modeColors.bikes, Modifier.padding(Spacing.medium)) {
                Text(text = "BiciMAD", modifier = Modifier.padding(Spacing.small))
            }
        }
    }
}
