package com.vxmad.transport.flags

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.R
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.ScreenHeader
import org.koin.compose.koinInject

/** Every [FeatureFlag] and whether it is on. A change is applied at once. Only in debug builds. */
@Composable
fun FlagsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, flags: SavedFeatureFlags = koinInject()) {
    val on by flags.on.collectAsStateWithLifecycle()
    FlagsContent(on, onChange = flags::set, onReset = flags::reset, onBack = onBack, modifier = modifier)
}

@Composable
private fun FlagsContent(
    on: Set<FeatureFlag>,
    onChange: (FeatureFlag, Boolean) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.flags_title), onBack = onBack)
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            FeatureFlag.entries.forEach { flag ->
                ListCell(
                    title = stringResource(flag.nameRes),
                    modifier = Modifier.toggleable(
                        value = flag in on,
                        role = Role.Switch,
                        onValueChange = { onChange(flag, it) },
                    ),
                    subtitle = stringResource(
                        if (flag.isOnByDefault) R.string.flags_on_by_default else R.string.flags_off_by_default,
                    ),
                    trailing = { Switch(checked = flag in on, onCheckedChange = null) },
                )
            }
            TextButton(onClick = onReset, modifier = Modifier.padding(horizontal = Spacing.small)) {
                Text(stringResource(R.string.flags_reset))
            }
        }
    }
}

@get:StringRes
private val FeatureFlag.nameRes: Int
    get() = when (this) {
        FeatureFlag.FAVOURITES_TAB -> R.string.flags_favourites_tab
        FeatureFlag.HOME_WEATHER -> R.string.flags_home_weather
    }

@ThemePreviews
@Composable
private fun FlagsContentPreview() {
    TransporteMadridTheme {
        Surface {
            FlagsContent(on = setOf(FeatureFlag.HOME_WEATHER), onChange = { _, _ -> }, onReset = {}, onBack = {})
        }
    }
}
