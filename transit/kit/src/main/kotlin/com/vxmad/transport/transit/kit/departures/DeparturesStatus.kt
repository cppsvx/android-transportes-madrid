package com.vxmad.transport.transit.kit.departures

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.departures.clockTime
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.formatDateAndTime

/** Says where the departures come from and from when they are, and warns if they are worse than usual. */
@Composable
internal fun DeparturesStatus(
    state: DeparturesUiState,
    timetableRefresh: RefreshState,
    onRefresh: () -> Unit,
    onUpdateTimetable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        if (state.board.realTime == RealTimeState.UNAVAILABLE) {
            WarningBanner(message = stringResource(R.string.kit_live_unavailable))
        }
        if (state.timetable.isStale) StaleTimetable(timetableRefresh, onUpdateTimetable)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                RealTimeText(state)
                state.timetable.updatedAt?.let {
                    StatusText(stringResource(R.string.kit_timetable_updated, formatDateAndTime(it)))
                }
            }
            // For those who cannot pull the list.
            IconButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                Icon(painterResource(R.drawable.kit_ic_refresh), stringResource(R.string.kit_departures_refresh))
            }
        }
    }
}

/** Like [DeparturesStatus], for what comes only from the timetable. */
@Composable
internal fun TimetableStatus(
    timetable: FeedStatus,
    refresh: RefreshState,
    onUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        if (timetable.isStale) StaleTimetable(refresh, onUpdate)
        timetable.updatedAt?.let { StatusText(stringResource(R.string.kit_timetable_updated, formatDateAndTime(it))) }
    }
}

@Composable
private fun RealTimeText(state: DeparturesUiState) {
    when (state.board.realTime) {
        RealTimeState.UNSUPPORTED -> StatusText(stringResource(R.string.kit_live_unsupported))

        RealTimeState.LOADING -> StatusText(stringResource(R.string.kit_live_loading))

        RealTimeState.LIVE -> Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiveIcon(contentDescription = null)
            val time = state.realTimeUpdatedAt?.let { clockTime(it, madridTimeZone) }
            StatusText(time?.let { stringResource(R.string.kit_live_updated, it) } ?: stringResource(R.string.kit_live))
        }

        // The banner says it.
        RealTimeState.UNAVAILABLE -> Unit
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun StaleTimetable(refresh: RefreshState, onUpdate: () -> Unit) {
    when (refresh) {
        RefreshState.RUNNING -> WarningBanner(message = stringResource(R.string.kit_timetable_updating))

        RefreshState.WAITING -> WarningBanner(message = stringResource(R.string.kit_timetable_waiting))

        RefreshState.IDLE -> WarningBanner(message = stringResource(R.string.kit_timetable_stale)) {
            BannerButton(text = stringResource(R.string.kit_timetable_update), onClick = onUpdate)
        }

        RefreshState.UNAVAILABLE -> WarningBanner(message = stringResource(R.string.kit_timetable_stale))
    }
}

@ThemePreviews
@Composable
private fun DeparturesStatusPreview() {
    TransporteMadridTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
                RealTimeState.entries.forEach { realTime ->
                    DeparturesStatus(
                        state = previewDepartures(realTime, isTimetableStale = realTime == RealTimeState.UNAVAILABLE),
                        timetableRefresh = RefreshState.IDLE,
                        onRefresh = {},
                        onUpdateTimetable = {},
                    )
                }
            }
        }
    }
}
