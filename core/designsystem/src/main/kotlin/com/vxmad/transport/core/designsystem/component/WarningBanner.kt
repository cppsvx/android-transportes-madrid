package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/**
 * Says that what is below it is not complete or can be out of date. TalkBack reads it when it
 * appears. [action] is an optional button, usually a [BannerButton].
 */
@Composable
fun WarningBanner(message: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)) {
            Text(
                text = message,
                modifier = Modifier
                    .padding(vertical = Spacing.extraSmall)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
            )
            action()
        }
    }
}

/** A button with the colour of the text of its [WarningBanner]. */
@Composable
fun BannerButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        // The colour of the theme for buttons does not contrast with the banner.
        Text(text = text, color = MaterialTheme.colorScheme.onErrorContainer)
    }
}

@ThemePreviews
@Composable
private fun WarningBannerPreview() {
    TransporteMadridTheme {
        Surface {
            WarningBanner(message = "El horario puede ser antiguo.", modifier = Modifier.padding(Spacing.medium)) {
                BannerButton(text = "Actualizar el horario", onClick = {})
            }
        }
    }
}
