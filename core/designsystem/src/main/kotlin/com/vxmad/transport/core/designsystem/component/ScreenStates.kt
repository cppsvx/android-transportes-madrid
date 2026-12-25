package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.vxmad.transport.core.designsystem.R
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

// These states do not scroll. Put them inside something that does, so that large text is not cut.

/** Shown while there is nothing to show yet. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.designsystem_loading)
    StateColumn(modifier) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
    }
}

/** Shown when the data loaded but there is none. [message] says why, or what to do. */
@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier) {
    StateColumn(modifier) {
        StateMessage(message)
    }
}

/** Shown when the data could not load. [message] says what failed. */
@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    StateColumn(modifier) {
        Icon(
            painter = painterResource(R.drawable.designsystem_ic_error),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
        )
        StateMessage(message)
        Button(onClick = onRetry) {
            Text(text = stringResource(R.string.designsystem_retry))
        }
    }
}

@Composable
private fun StateColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.extraLarge),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** TalkBack reads it when it appears, without moving the focus. */
@Composable
private fun StateMessage(text: String) {
    Text(
        text = text,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@ThemePreviews
@Composable
private fun LoadingStatePreview() {
    TransporteMadridTheme {
        Surface { LoadingState() }
    }
}

@ThemePreviews
@Composable
private fun EmptyStatePreview() {
    TransporteMadridTheme {
        Surface { EmptyState(message = "No hay salidas en las próximas horas.") }
    }
}

@ThemePreviews
@Composable
private fun ErrorStatePreview() {
    TransporteMadridTheme {
        Surface { ErrorState(message = "No se han podido cargar las salidas.", onRetry = {}) }
    }
}
