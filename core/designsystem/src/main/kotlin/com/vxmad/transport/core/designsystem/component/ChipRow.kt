package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** A row of filters that scrolls sideways. At most one is selected; none if [selectedIndex] is null. */
@Composable
fun ChipRow(
    labels: List<String>,
    selectedIndex: Int?,
    onChipClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = index == selectedIndex,
                onClick = { onChipClick(index) },
                label = { Text(text = label) },
            )
        }
    }
}

@ThemePreviews
@Composable
private fun ChipRowPreview() {
    TransporteMadridTheme {
        Surface {
            ChipRow(
                labels = listOf("Todos", "Metro", "Cercanías", "EMT", "Interurbanos"),
                selectedIndex = 0,
                onChipClick = {},
            )
        }
    }
}
