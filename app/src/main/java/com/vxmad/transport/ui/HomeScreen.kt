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
import com.vxmad.transport.TransportModesViewModel
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.koin.androidx.compose.koinViewModel

/** Placeholder home: lists the transport modes until their features exist. */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: TransportModesViewModel = koinViewModel(),
) {
    TransportModeList(modes = viewModel.modes, modifier = modifier)
}

@Composable
private fun TransportModeList(modes: List<TransportMode>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Text(
            text = stringResource(R.string.tab_home),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        modes.forEach { mode ->
            Text(text = stringResource(mode.nameRes))
        }
    }
}

@get:StringRes
private val TransportMode.nameRes: Int
    get() = when (this) {
        TransportMode.METRO -> R.string.mode_metro
        TransportMode.CERCANIAS -> R.string.mode_cercanias
        TransportMode.EMT_BUS -> R.string.mode_emt_bus
        TransportMode.INTERURBAN_BUS -> R.string.mode_interurban_bus
    }

@ThemePreviews
@Composable
private fun TransportModeListPreview() {
    TransporteMadridTheme {
        Surface {
            TransportModeList(modes = TransportMode.entries)
        }
    }
}
