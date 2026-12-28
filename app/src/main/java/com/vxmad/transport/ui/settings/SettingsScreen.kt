package com.vxmad.transport.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.BuildConfig
import com.vxmad.transport.CleaningState
import com.vxmad.transport.R
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.ThemeChoice
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.nameRes
import org.koin.androidx.compose.koinViewModel
import com.vxmad.transport.transit.kit.R as KitR

/** What the user can change of the whole app. Each change is applied at once. [debugRow] is empty in release. */
@Composable
fun SettingsScreen(
    onOpenLicences: () -> Unit,
    modifier: Modifier = Modifier,
    debugRow: @Composable () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cleaning by viewModel.cleaning.collectAsStateWithLifecycle()
    SettingsContent(
        settings = settings,
        cleaning = cleaning,
        onChange = viewModel::update,
        onClearCache = viewModel::clearCache,
        onOpenLicences = onOpenLicences,
        modifier = modifier,
        debugRow = debugRow,
    )
}

@Composable
internal fun SettingsContent(
    settings: Settings?,
    cleaning: CleaningState,
    onChange: ((Settings) -> Settings) -> Unit,
    onClearCache: () -> Unit,
    onOpenLicences: () -> Unit,
    modifier: Modifier = Modifier,
    debugRow: @Composable () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.settings_title),
            modifier = Modifier
                .padding(Spacing.medium)
                .semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        // It takes a moment to read them, and the wrong ones must not flash.
        if (settings == null) return@Column
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Choices(
                titleRes = R.string.settings_theme,
                options = ThemeChoice.entries,
                selected = settings.theme,
                label = { stringResource(it.nameRes) },
                onSelect = { theme -> onChange { it.copy(theme = theme) } },
            )
            Choices(
                titleRes = R.string.settings_default_mode,
                options = listOf(null) + TransportMode.entries,
                selected = settings.defaultMode,
                label = { stringResource(it?.nameRes ?: R.string.settings_default_mode_none) },
                onSelect = { mode -> onChange { it.copy(defaultMode = mode) } },
                explanationRes = R.string.settings_default_mode_explanation,
            )
            SectionHeader(stringResource(R.string.settings_data))
            MobileDataRow(settings.usesMobileData, onChange = { uses -> onChange { it.copy(usesMobileData = uses) } })
            ClearCacheRow(cleaning, onClearCache)
            SectionHeader(stringResource(R.string.settings_about))
            ListCell(
                title = stringResource(R.string.licences_title),
                subtitle = stringResource(R.string.settings_licences_explanation),
                trailing = { Icon(painterResource(KitR.drawable.kit_ic_chevron_right), contentDescription = null) },
                onClick = onOpenLicences,
            )
            ListCell(title = stringResource(R.string.settings_version), subtitle = BuildConfig.VERSION_NAME)
            debugRow()
        }
    }
}

@get:StringRes
private val ThemeChoice.nameRes: Int
    get() = when (this) {
        ThemeChoice.SYSTEM -> R.string.settings_theme_system
        ThemeChoice.LIGHT -> R.string.settings_theme_light
        ThemeChoice.DARK -> R.string.settings_theme_dark
    }

/** Several options, with one selected. */
@Composable
private fun <T> Choices(
    @StringRes titleRes: Int,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    @StringRes explanationRes: Int? = null,
) {
    SectionHeader(stringResource(titleRes))
    if (explanationRes != null) ListCell(title = stringResource(explanationRes))
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            ListCell(
                title = label(option),
                modifier = Modifier.selectable(
                    selected = option == selected,
                    role = Role.RadioButton,
                    onClick = { onSelect(option) },
                ),
                leading = { RadioButton(selected = option == selected, onClick = null) },
            )
        }
    }
}

@Composable
private fun MobileDataRow(usesMobileData: Boolean, onChange: (Boolean) -> Unit) {
    ListCell(
        title = stringResource(R.string.settings_mobile_data),
        modifier = Modifier.toggleable(value = usesMobileData, role = Role.Switch, onValueChange = onChange),
        subtitle = stringResource(R.string.settings_mobile_data_explanation),
        trailing = { Switch(checked = usesMobileData, onCheckedChange = null) },
    )
}

@Composable
private fun ClearCacheRow(cleaning: CleaningState, onClear: () -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    ListCell(
        title = stringResource(R.string.settings_clear),
        // TalkBack reads how it ends.
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        subtitle = stringResource(
            when (cleaning) {
                CleaningState.IDLE -> R.string.settings_clear_explanation
                CleaningState.RUNNING -> R.string.settings_clear_running
                CleaningState.DONE -> R.string.settings_clear_done
                CleaningState.FAILED -> R.string.settings_clear_failed
            },
        ),
        onClick = if (cleaning == CleaningState.RUNNING) null else ({ isAsking = true }),
    )
    if (isAsking) {
        ClearCacheDialog(
            onConfirm = {
                isAsking = false
                onClear()
            },
            onDismiss = { isAsking = false },
        )
    }
}

@Composable
private fun ClearCacheDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_clear_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_clear_cancel)) }
        },
        title = { Text(stringResource(R.string.settings_clear_question)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_clear_warning))
            }
        },
    )
}

@ThemePreviews
@Composable
private fun SettingsContentPreview() {
    TransporteMadridTheme {
        Surface {
            SettingsContent(
                settings = Settings(defaultMode = TransportMode.CERCANIAS),
                cleaning = CleaningState.IDLE,
                onChange = {},
                onClearCache = {},
                onOpenLicences = {},
            )
        }
    }
}
