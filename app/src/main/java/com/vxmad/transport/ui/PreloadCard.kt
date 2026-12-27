package com.vxmad.transport.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.Preload
import com.vxmad.transport.PreloadStep
import com.vxmad.transport.R
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.designsystem.R as DesignR

/** The progress of the first download. Each transport mode is a step, because its size is not known before. */
@Composable
internal fun PreloadCard(preload: Preload, onDownload: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                text = stringResource(R.string.preload_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(
                progress = { preload.downloaded.toFloat() / preload.total },
                // The text below says the same.
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {},
            )
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(
                    text = stringResource(R.string.preload_progress, preload.downloaded, preload.total),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(preload.step.textRes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            preload.step.buttonRes?.let { Button(onClick = onDownload) { Text(stringResource(it)) } }
        }
    }
}

private val PreloadStep.textRes: Int
    get() = when (this) {
        PreloadStep.RUNNING -> R.string.preload_running
        PreloadStep.NEEDS_WIFI -> R.string.preload_needs_wifi
        PreloadStep.NEEDS_NETWORK -> R.string.preload_needs_network
        PreloadStep.WAITING -> R.string.preload_waiting
        PreloadStep.FAILED -> R.string.preload_failed
    }

/** Null if there is nothing to ask for. */
private val PreloadStep.buttonRes: Int?
    get() = when (this) {
        PreloadStep.RUNNING, PreloadStep.WAITING -> null
        PreloadStep.NEEDS_WIFI, PreloadStep.NEEDS_NETWORK -> R.string.preload_now
        PreloadStep.FAILED -> DesignR.string.designsystem_retry
    }

@ThemePreviews
@Composable
private fun PreloadCardPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                PreloadStep.entries.forEach {
                    PreloadCard(Preload(downloaded = 1, total = 4, step = it), onDownload = {})
                }
            }
        }
    }
}
