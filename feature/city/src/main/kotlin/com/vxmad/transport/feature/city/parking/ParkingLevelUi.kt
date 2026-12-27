package com.vxmad.transport.feature.city.parking

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.parking.MAX_FEW_SPACES
import com.vxmad.transport.core.common.parking.ParkingLevel
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.modeColors
import com.vxmad.transport.feature.city.R

private val dotSize = 12.dp

/** They are the same in the map, its legend and the list. */
internal val ParkingLevel.accent: ModeAccent
    @Composable get() = when (this) {
        ParkingLevel.MANY -> MaterialTheme.modeColors.parking
        ParkingLevel.FEW -> MaterialTheme.modeColors.few
        ParkingLevel.NONE -> with(MaterialTheme.colorScheme) { ModeAccent(error, onError) }
        ParkingLevel.UNKNOWN -> with(MaterialTheme.colorScheme) { ModeAccent(onSurfaceVariant, surface) }
    }

@Composable
internal fun levelAccents(): Map<ParkingLevel, ModeAccent> = ParkingLevel.entries.associateWith { it.accent }

@get:StringRes
private val ParkingLevel.textRes: Int
    get() = when (this) {
        ParkingLevel.MANY -> R.string.parking_level_many
        ParkingLevel.FEW -> R.string.parking_level_few
        ParkingLevel.NONE -> R.string.parking_full
        ParkingLevel.UNKNOWN -> R.string.parking_level_unknown
    }

/** What the colours of the map mean. */
@Composable
internal fun ParkingLegend(modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        ParkingLevel.entries.forEach { level ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(dotSize).background(level.accent.container, CircleShape))
                Text(stringResource(level.textRes, MAX_FEW_SPACES), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
