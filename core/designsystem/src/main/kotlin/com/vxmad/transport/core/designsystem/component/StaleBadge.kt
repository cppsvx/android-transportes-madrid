package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.designsystem.R
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** Says that the data next to it can be out of date. */
@Composable
fun StaleBadge(modifier: Modifier = Modifier) {
    Badge(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Text(text = stringResource(R.string.designsystem_stale))
    }
}

@ThemePreviews
@Composable
private fun StaleBadgePreview() {
    TransporteMadridTheme {
        Surface {
            StaleBadge(modifier = Modifier.padding(Spacing.medium))
        }
    }
}
