package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.LoadingState

/** Shown while no timetable has been downloaded. */
@Composable
internal fun NoStops(isDownloading: Boolean, onDownload: () -> Unit) {
    if (isDownloading) {
        Column {
            LoadingState()
            EmptyState(message = stringResource(R.string.kit_search_downloading))
        }
    } else {
        ErrorState(message = stringResource(R.string.kit_search_no_stops), onRetry = onDownload)
    }
}
