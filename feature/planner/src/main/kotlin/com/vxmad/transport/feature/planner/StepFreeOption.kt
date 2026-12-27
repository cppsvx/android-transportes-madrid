package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.nameRes

/** To use only stops that are accessible in a wheelchair. [modes] are those that say which ones are. */
@Composable
internal fun StepFreeOption(
    isChecked: Boolean,
    modes: List<TransportMode>,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The whole row is the switch, for the fingers and for TalkBack.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, role = Role.Switch, onValueChange = onChange)
            .padding(Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.planner_step_free), style = MaterialTheme.typography.bodyLarge)
            if (modes.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.planner_step_free_modes,
                        modes.map { stringResource(it.nameRes) }.joinToString(),
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Switch(checked = isChecked, onCheckedChange = null)
    }
}

@ThemePreviews
@Composable
private fun StepFreeOptionPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                listOf(true, false).forEach {
                    StepFreeOption(it, listOf(TransportMode.METRO, TransportMode.CERCANIAS), onChange = {})
                }
            }
        }
    }
}
