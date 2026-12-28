package com.vxmad.transport.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.designsystem.component.StaleBadge
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.designsystem.theme.modeColors
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.transit.kit.R as KitR

/** A button as wide as the screen, with its margins. TalkBack does not read the [badge]: the [title] says the same. */
@Composable
internal fun HomeCard(
    title: String,
    badge: @Composable () -> Unit,
    onClick: () -> Unit,
    subtitle: String? = null,
    isStale: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall)
            .semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clearAndSetSemantics {}) { badge() }
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (isStale) StaleBadge()
            Icon(painterResource(KitR.drawable.kit_ic_chevron_right), contentDescription = null)
        }
    }
}

/** Its icon is as big as a [ModeBadge]. What is not a transport has the colours of the theme. */
@Composable
internal fun IconCard(
    @StringRes titleRes: Int,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    accent: ModeAccent = ModeAccent(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary),
) {
    HomeCard(
        title = stringResource(titleRes),
        badge = {
            ModeSurface(accent, Modifier.size(width = 40.dp, height = 32.dp)) {
                Icon(painterResource(iconRes), contentDescription = null, Modifier.padding(Spacing.extraSmall))
            }
        },
        onClick = onClick,
    )
}

@ThemePreviews
@Composable
private fun IconCardsPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                IconCard(
                    CityR.string.parking_title,
                    CityR.drawable.city_ic_parking,
                    onClick = {},
                    MaterialTheme.modeColors.parking,
                )
                IconCard(KitR.string.kit_nearby, KitR.drawable.kit_ic_my_location, onClick = {})
                IconCard(KitR.string.kit_alerts, KitR.drawable.kit_ic_alert, onClick = {})
                IconCard(CityR.string.fares_title, CityR.drawable.city_ic_fares, onClick = {})
            }
        }
    }
}
