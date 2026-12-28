package com.vxmad.transport.transit.kit

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.ModeColors
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.designsystem.theme.modeColors
import com.vxmad.transport.core.map.R as MapR

@get:StringRes
val TransportMode.nameRes: Int
    get() = when (this) {
        TransportMode.METRO -> R.string.kit_mode_metro
        TransportMode.CERCANIAS -> R.string.kit_mode_cercanias
        TransportMode.EMT_BUS -> R.string.kit_mode_emt_bus
        TransportMode.INTERURBAN_BUS -> R.string.kit_mode_interurban_bus
    }

/** Who runs the lines. Many companies run the interurban buses, for the authority that is named here. */
@get:StringRes
internal val TransportMode.operatorRes: Int
    get() = when (this) {
        TransportMode.METRO -> R.string.kit_operator_metro
        TransportMode.CERCANIAS -> R.string.kit_operator_renfe
        TransportMode.EMT_BUS -> R.string.kit_operator_emt
        TransportMode.INTERURBAN_BUS -> R.string.kit_operator_crtm
    }

@get:StringRes
val TransportMode.shortNameRes: Int
    get() = when (this) {
        TransportMode.METRO -> R.string.kit_mode_metro_short
        TransportMode.CERCANIAS -> R.string.kit_mode_cercanias_short
        TransportMode.EMT_BUS -> R.string.kit_mode_emt_bus_short
        TransportMode.INTERURBAN_BUS -> R.string.kit_mode_interurban_bus_short
    }

/** Those of the trains are also on the map. The interurban buses have none. */
@get:DrawableRes
private val TransportMode.logoRes: Int?
    get() = when (this) {
        TransportMode.METRO -> MapR.drawable.map_logo_metro
        TransportMode.CERCANIAS -> MapR.drawable.map_logo_cercanias
        TransportMode.EMT_BUS -> R.drawable.kit_logo_emt
        TransportMode.INTERURBAN_BUS -> null
    }

internal val TransportMode.accent: ModeAccent
    @Composable get() = MaterialTheme.modeColors.of(this)

fun ModeColors.of(mode: TransportMode): ModeAccent = when (mode) {
    TransportMode.METRO -> metro
    TransportMode.CERCANIAS -> cercanias
    TransportMode.EMT_BUS -> emtBus
    TransportMode.INTERURBAN_BUS -> interurbanBus
}

/** The logo of a mode or, without one, a short sign. TalkBack reads its whole name. */
@Composable
fun ModeBadge(mode: TransportMode, modifier: Modifier = Modifier) {
    val name = stringResource(mode.nameRes)
    val named = modifier.clearAndSetSemantics { contentDescription = name }
    val logo = mode.logoRes
    if (logo == null) {
        ModeSign(mode, named)
    } else {
        // As wide as the signs. Each logo keeps its own shape inside.
        Image(painterResource(logo), contentDescription = null, named.size(width = 40.dp, height = 32.dp))
    }
}

@Composable
private fun ModeSign(mode: TransportMode, modifier: Modifier) {
    ModeSurface(mode.accent, modifier) {
        Text(
            text = stringResource(mode.shortNameRes),
            modifier = Modifier
                .widthIn(min = 40.dp)
                .padding(horizontal = Spacing.extraSmall, vertical = Spacing.extraSmall),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@ThemePreviews
@Composable
private fun ModeBadgePreview() {
    TransporteMadridTheme {
        Surface {
            Column(
                modifier = Modifier.padding(Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                TransportMode.entries.forEach { ModeBadge(it) }
            }
        }
    }
}
