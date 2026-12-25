package com.vxmad.transport.feature.widgets

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

@ThemePreviews
@Composable
private fun WidgetsThemePreview() {
    TransporteMadridTheme {
        Surface {
            Surface(
                modifier = Modifier.padding(Spacing.medium),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(text = "Próximas salidas", modifier = Modifier.padding(Spacing.large))
            }
        }
    }
}
