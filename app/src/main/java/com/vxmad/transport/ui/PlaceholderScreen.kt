package com.vxmad.transport.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.R
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** Stands in for a tab whose feature is not built yet. */
@Composable
fun PlaceholderScreen(
    @StringRes titleRes: Int,
    @StringRes messageRes: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Text(
            text = stringResource(titleRes),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(text = stringResource(messageRes))
    }
}

@ThemePreviews
@Composable
private fun PlaceholderScreenPreview() {
    TransporteMadridTheme {
        Surface {
            PlaceholderScreen(titleRes = R.string.tab_favourites, messageRes = R.string.placeholder_favourites)
        }
    }
}
