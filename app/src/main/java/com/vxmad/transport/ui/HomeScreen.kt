package com.vxmad.transport.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.ModeUiState
import com.vxmad.transport.R
import com.vxmad.transport.TransportModesViewModel
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.StaleBadge
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.nameRes
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Instant

/** Leads to the search, and lists the transport modes and the state of their timetables. */
@Composable
fun HomeScreen(
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransportModesViewModel = koinViewModel(),
) {
    val modes by viewModel.modes.collectAsStateWithLifecycle()
    HomeContent(
        modes = modes,
        onSearchClick = onSearchClick,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

@Composable
private fun HomeContent(
    modes: List<ModeUiState>,
    onSearchClick: () -> Unit,
    onRefresh: (TransportMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = Spacing.medium),
    ) {
        Text(
            text = stringResource(R.string.tab_home),
            modifier = Modifier
                .padding(horizontal = Spacing.medium)
                .semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        SearchButton(onClick = onSearchClick, modifier = Modifier.padding(Spacing.medium))
        modes.forEach { state ->
            TransportModeRow(state = state, onRefresh = { onRefresh(state.mode) })
        }
    }
}

/** Looks like the field of the search screen, which it opens. */
@Composable
private fun SearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null)
            Text(text = stringResource(R.string.home_search), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun TransportModeRow(state: ModeUiState, onRefresh: () -> Unit) {
    val name = stringResource(state.mode.nameRes)
    ListCell(
        title = name,
        subtitle = timetableText(state),
        trailing = if (state.status?.isStale == true) {
            { StaleBadge() }
        } else {
            null
        },
    )
    if (state.canRefresh) {
        TextButton(onClick = onRefresh, modifier = Modifier.padding(horizontal = Spacing.small)) {
            Text(text = stringResource(R.string.timetable_refresh, name))
        }
    }
}

/** Null while it is not known. */
@Composable
private fun timetableText(state: ModeUiState): String? = when (state.refresh) {
    null -> null
    RefreshState.UNAVAILABLE -> stringResource(R.string.timetable_unavailable)
    RefreshState.WAITING -> stringResource(R.string.timetable_waiting)
    RefreshState.RUNNING -> stringResource(R.string.timetable_updating)
    RefreshState.IDLE -> state.status?.let { timetableText(it) }
}

@Composable
private fun timetableText(status: FeedStatus): String {
    val date = status.updatedAt?.let { formatDate(it) }
    val hasFailed = status.hasLastUpdateFailed
    return when {
        date == null && hasFailed -> stringResource(R.string.timetable_missing_failed)
        date == null -> stringResource(R.string.timetable_missing)
        hasFailed -> stringResource(R.string.timetable_updated_failed, date)
        else -> stringResource(R.string.timetable_updated, date)
    }
}

@Composable
private fun formatDate(time: Instant): String = DateUtils.formatDateTime(
    LocalContext.current,
    time.toEpochMilliseconds(),
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
)

@ThemePreviews
@Composable
private fun HomeContentPreview() {
    val updated = Instant.parse("2026-12-25T11:30:00Z")
    TransporteMadridTheme {
        Surface {
            HomeContent(
                modes = listOf(
                    previewState(TransportMode.METRO, updatedAt = null, refresh = RefreshState.UNAVAILABLE),
                    previewState(TransportMode.CERCANIAS, updatedAt = updated),
                    previewState(TransportMode.EMT_BUS, updatedAt = updated, hasFailed = true),
                    previewState(TransportMode.INTERURBAN_BUS, updatedAt = null, refresh = RefreshState.RUNNING),
                ),
                onSearchClick = {},
                onRefresh = {},
            )
        }
    }
}

private fun previewState(
    mode: TransportMode,
    updatedAt: Instant?,
    hasFailed: Boolean = false,
    refresh: RefreshState = RefreshState.IDLE,
) = ModeUiState(mode, FeedStatus(mode, updatedAt, hasLastUpdateFailed = hasFailed, isStale = hasFailed), refresh)
