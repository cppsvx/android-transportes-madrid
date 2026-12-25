package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
private fun PlannerThemePreview() {
    TransporteMadridTheme {
        Surface {
            Row(
                modifier = Modifier.padding(Spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                ModeSurface(MaterialTheme.modeColors.metro) {
                    Text(text = "Metro", modifier = Modifier.padding(Spacing.small))
                }
                ModeSurface(MaterialTheme.modeColors.cercanias) {
                    Text(text = "Cercanías", modifier = Modifier.padding(Spacing.small))
                }
            }
        }
    }
}
