package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.LoadingState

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
