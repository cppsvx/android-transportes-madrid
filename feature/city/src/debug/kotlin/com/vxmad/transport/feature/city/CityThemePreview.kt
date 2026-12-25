package com.vxmad.transport.feature.city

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
private fun CityThemePreview() {
    TransporteMadridTheme {
        Surface {
            Surface(
                modifier = Modifier.padding(Spacing.medium),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(text = "Aparcamientos", modifier = Modifier.padding(Spacing.medium))
            }
        }
    }
}
