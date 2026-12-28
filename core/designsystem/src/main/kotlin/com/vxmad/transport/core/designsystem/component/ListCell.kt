package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.designsystem.theme.modeColors

/** One row of a list. Without [onClick] it is plain text and does not react to touch. */
@Composable
fun ListCell(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    ListItem(
        modifier = if (onClick == null) modifier else modifier.clickable(role = Role.Button, onClick = onClick),
        supportingContent = subtitle?.let { { Text(text = it) } },
        leadingContent = leading,
        trailingContent = trailing?.let { { TargetsForFingers(it) } },
    ) {
        Text(text = title)
    }
}

/** Material's row removes the minimum size of what it has inside, and its buttons would be of 40 dp. */
@Composable
private fun TargetsForFingers(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 48.dp, content)
}

@ThemePreviews
@Composable
private fun ListCellPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                ListCell(title = "Sol")
                ListCell(
                    title = "Atocha",
                    subtitle = "Líneas C-1, C-2, C-3, C-4, C-5, C-7, C-8 y C-10",
                    leading = {
                        ModeSurface(MaterialTheme.modeColors.cercanias) {
                            Text(text = "C-1", modifier = Modifier.padding(Spacing.extraSmall))
                        }
                    },
                    trailing = { AlertBadge(count = 2) },
                    onClick = {},
                )
            }
        }
    }
}
