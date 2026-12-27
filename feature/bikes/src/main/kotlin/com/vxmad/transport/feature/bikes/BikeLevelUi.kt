package com.vxmad.transport.feature.bikes

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.bikes.BikeLevel
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.MAX_FEW_BIKES
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.designsystem.theme.modeColors

private val dotSize = 12.dp
internal val ringWidth = 3.dp

/** They are the same in the map, its legend and the list. */
internal val BikeLevel.accent: ModeAccent
    @Composable get() = when (this) {
        BikeLevel.MANY -> MaterialTheme.modeColors.bikes
        BikeLevel.FEW -> MaterialTheme.modeColors.fewBikes
        BikeLevel.NONE -> with(MaterialTheme.colorScheme) { ModeAccent(error, onError) }
        BikeLevel.UNKNOWN -> with(MaterialTheme.colorScheme) { ModeAccent(onSurfaceVariant, surface) }
    }

@Composable
internal fun levelAccents(): Map<BikeLevel, ModeAccent> = BikeLevel.entries.associateWith { it.accent }

@get:StringRes
private val BikeLevel.textRes: Int
    get() = when (this) {
        BikeLevel.MANY -> R.string.bikes_level_many
        BikeLevel.FEW -> R.string.bikes_level_few
        BikeLevel.NONE -> R.string.bikes_level_none
        BikeLevel.UNKNOWN -> R.string.bikes_level_unknown
    }

/** What the colours of the map mean, and the rings of those [systems] that have one. */
@Composable
internal fun BikesLegend(systems: List<BikeSystem>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        BikeLevel.entries.forEach { level ->
            LegendEntry(
                text = stringResource(level.textRes, MAX_FEW_BIKES),
                dot = Modifier.background(level.accent.container, CircleShape),
            )
        }
        systems.forEach { system ->
            system.ring?.let { ring ->
                LegendEntry(stringResource(system.nameRes), Modifier.border(ringWidth, ring, CircleShape))
            }
        }
    }
}

@Composable
private fun LegendEntry(text: String, dot: Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(dotSize).then(dot))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@ThemePreviews
@Composable
private fun BikesLegendPreview() {
    TransporteMadridTheme {
        Surface { BikesLegend(BikeSystem.entries) }
    }
}
