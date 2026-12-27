package com.vxmad.transport.feature.bikes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.AttributionLinks
import com.vxmad.transport.transit.kit.R as KitR

@get:StringRes
internal val BikeSystem.nameRes: Int
    get() = when (this) {
        BikeSystem.BICIMAD -> R.string.bikes_bicimad
        BikeSystem.BIBO -> R.string.bikes_bibo
    }

/** Around the stations of the smaller operators, to tell them from those of BiciMAD. Null if there is none. */
internal val BikeSystem.ring: Color?
    @Composable get() = when (this) {
        BikeSystem.BICIMAD -> null
        BikeSystem.BIBO -> MaterialTheme.colorScheme.onSurface
    }

@Composable
internal fun systemRings(): Map<BikeSystem, Color> =
    BikeSystem.entries.mapNotNull { system -> system.ring?.let { system to it } }.toMap()

/** To see the stations of only one operator. Null is all of them. */
@Composable
internal fun SystemChips(selected: BikeSystem?, onSelect: (BikeSystem?) -> Unit) {
    val options = listOf(null) + BikeSystem.entries
    ChipRow(
        labels = options.map { stringResource(it?.nameRes ?: R.string.bikes_all) },
        selectedIndex = options.indexOf(selected),
        onChipClick = { onSelect(options[it]) },
    )
}

/** Says that nobody knows how many bikes [systems] have. Nothing if there are none. */
@Composable
internal fun UnavailableSystems(systems: List<BikeSystem>) {
    if (systems.isEmpty()) return
    val names = systems.map { stringResource(it.nameRes) }
    WarningBanner(
        message = stringResource(R.string.bikes_system_unavailable, names.joinToString()),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    )
}

/** Credits the operators of [systems], as [com.vxmad.transport.transit.kit.DataAttribution]. */
@Composable
fun BikesAttribution(systems: List<BikeSystem> = BikeSystem.entries) {
    AttributionLinks(
        systems.map {
            when (it) {
                BikeSystem.BICIMAD -> stringResource(KitR.string.kit_attribution_emt) to "https://www.bicimad.com"
                BikeSystem.BIBO -> stringResource(R.string.bikes_attribution_bibo) to "https://www.biciboadilla.com"
            }
        },
    )
}
