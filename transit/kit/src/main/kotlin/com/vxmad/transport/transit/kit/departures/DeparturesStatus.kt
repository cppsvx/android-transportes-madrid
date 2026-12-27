package com.vxmad.transport.transit.kit.departures

import androidx.annotation.StringRes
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
import com.vxmad.transport.transit.kit.nameRes
import kotlin.time.Instant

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
        if (state.timetable.isStale) StaleTimetable(timetableRefresh, onUpdate = onUpdateTimetable)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                RealTimeText(state.board.realTime, state.realTimeUpdatedAt)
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

/** Like [DeparturesStatus], for what comes only from the timetable. It also says if there is none. */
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
        val hasTimetable = timetable.hasTimetable
        if (timetable.isStale) StaleTimetable(refresh, onUpdate, hasTimetable)
        if (!hasTimetable) {
            val mode = stringResource(timetable.mode.nameRes)
            Text(
                text = stringResource(R.string.kit_timetable_unpublished, mode),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        timetable.updatedAt?.let {
            val textRes = if (hasTimetable) R.string.kit_timetable_updated else R.string.kit_data_updated
            StatusText(stringResource(textRes, formatDateAndTime(it)))
        }
    }
}

/** Says if the times are real, and from when. It says nothing if they should be and are not: that needs a warning. */
@Composable
fun RealTimeText(realTime: RealTimeState, updatedAt: Instant?) {
    when (realTime) {
        RealTimeState.UNSUPPORTED -> StatusText(stringResource(R.string.kit_live_unsupported))

        RealTimeState.LOADING -> StatusText(stringResource(R.string.kit_live_loading))

        RealTimeState.LIVE -> Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiveIcon(contentDescription = null)
            val time = updatedAt?.let { clockTime(it, madridTimeZone) }
            StatusText(time?.let { stringResource(R.string.kit_live_updated, it) } ?: stringResource(R.string.kit_live))
        }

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

/** Without a timetable, it speaks of the data. */
@Composable
private fun StaleTimetable(refresh: RefreshState, onUpdate: () -> Unit, hasTimetable: Boolean = true) {
    @Composable
    fun text(@StringRes timetableRes: Int, @StringRes dataRes: Int) =
        stringResource(if (hasTimetable) timetableRes else dataRes)
    when (refresh) {
        RefreshState.RUNNING ->
            WarningBanner(message = text(R.string.kit_timetable_updating, R.string.kit_data_updating))

        RefreshState.WAITING ->
            WarningBanner(message = text(R.string.kit_timetable_waiting, R.string.kit_data_waiting))

        RefreshState.IDLE -> WarningBanner(message = text(R.string.kit_timetable_stale, R.string.kit_data_stale)) {
            BannerButton(text = text(R.string.kit_timetable_update, R.string.kit_data_update), onClick = onUpdate)
        }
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
