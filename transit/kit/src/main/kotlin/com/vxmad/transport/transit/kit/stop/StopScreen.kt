package com.vxmad.transport.transit.kit.stop

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.FavouriteButton
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stopDetails
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** A stop or station of any mode. */
@Composable
fun StopScreen(
    stop: StopRef,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StopViewModel = koinViewModel { parametersOf(stop) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StopContent(
        mode = stop.mode,
        state = state,
        onBack = onBack,
        onToggleFavourite = viewModel::toggleFavourite,
        modifier = modifier,
    )
}

@Composable
private fun StopContent(
    mode: TransportMode,
    state: StopUiState,
    onBack: () -> Unit,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val found = state as? StopUiState.Found
        ScreenHeader(
            title = found?.stop?.name ?: stringResource(mode.nameRes),
            onBack = onBack,
            action = {
                if (found != null) FavouriteButton(found.stop.name, found.isFavourite, onToggleFavourite)
            },
        )
        when (state) {
            StopUiState.Loading -> LoadingState()

            StopUiState.NotFound -> EmptyState(message = stringResource(R.string.kit_stop_not_found))

            is StopUiState.Found -> {
                ListCell(
                    title = stringResource(mode.nameRes),
                    subtitle = stopDetails(state.stop),
                    leading = { ModeBadge(mode) },
                )
                EmptyState(message = stringResource(R.string.kit_stop_no_departures_yet))
            }
        }
        DataAttribution(listOf(mode))
    }
}

@ThemePreviews
@Composable
private fun StopContentPreview() {
    TransporteMadridTheme {
        Surface {
            StopContent(
                mode = TransportMode.EMT_BUS,
                state = StopUiState.Found(previewStop(TransportMode.EMT_BUS, "Prado - Atocha", "81"), true),
                onBack = {},
                onToggleFavourite = {},
            )
        }
    }
}
