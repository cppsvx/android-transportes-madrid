package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.vxmad.transport.core.designsystem.R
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
        Chips(labels, selectedIndex, onChipClick)
    }
}

/** Like [ChipRow], but it uses more lines instead of scrolling. For few chips with long texts: all are visible. */
@Composable
fun ChipFlow(
    labels: List<String>,
    selectedIndex: Int?,
    onChipClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.padding(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Chips(labels, selectedIndex, onChipClick)
    }
}

@Composable
private fun Chips(labels: List<String>, selectedIndex: Int?, onChipClick: (index: Int) -> Unit) {
    labels.forEachIndexed { index, label ->
        val selected = index == selectedIndex
        FilterChip(
            selected = selected,
            onClick = { onChipClick(index) },
            label = { Text(text = label) },
            leadingIcon = if (selected) {
                { SelectedIcon() }
            } else {
                null
            },
        )
    }
}

/** Marks the selected chip without relying on colour. TalkBack already says that it is selected. */
@Composable
private fun SelectedIcon() {
    Icon(
        painter = painterResource(R.drawable.designsystem_ic_check),
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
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
