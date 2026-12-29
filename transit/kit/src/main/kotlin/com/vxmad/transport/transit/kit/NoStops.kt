package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.R as DesignR

/** Shown while no timetable has been downloaded. [download] is the state of what [onDownload] starts. */
@Composable
fun NoStops(download: RefreshState, onDownload: () -> Unit) {
    when (download) {
        RefreshState.RUNNING -> Column {
            LoadingState()
            EmptyState(message = stringResource(R.string.kit_search_downloading))
        }

        RefreshState.WAITING -> EmptyState(message = stringResource(R.string.kit_search_waiting))

        RefreshState.IDLE ->
            ErrorState(message = stringResource(R.string.kit_search_no_stops), onRetry = onDownload)
    }
}

/** The same as [NoStops], over something that can be used without the stops. */
@Composable
internal fun NoStopsBanner(download: RefreshState, onDownload: () -> Unit) {
    val message = when (download) {
        RefreshState.RUNNING -> R.string.kit_search_downloading
        RefreshState.WAITING -> R.string.kit_search_waiting
        RefreshState.IDLE -> R.string.kit_search_no_stops
    }
    WarningBanner(
        message = stringResource(message),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    ) {
        if (download == RefreshState.IDLE) BannerButton(stringResource(DesignR.string.designsystem_retry), onDownload)
    }
}
