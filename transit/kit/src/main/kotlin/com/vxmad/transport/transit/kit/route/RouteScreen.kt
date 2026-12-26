package com.vxmad.transport.transit.kit.route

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
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.displayName
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewRoute
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** A line of any mode. It has only its name until F06. */
@Composable
fun RouteScreen(
    route: RouteRef,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RouteViewModel = koinViewModel { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RouteContent(mode = route.mode, state = state, onBack = onBack, modifier = modifier)
}

@Composable
private fun RouteContent(mode: TransportMode, state: RouteUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val modeName = stringResource(mode.nameRes)
        val title = (state as? RouteUiState.Found)?.let { stringResource(R.string.kit_line, it.route.displayName) }
        ScreenHeader(title = title ?: modeName, onBack = onBack)
        when (state) {
            RouteUiState.Loading -> LoadingState()

            RouteUiState.NotFound -> EmptyState(message = stringResource(R.string.kit_line_not_found))

            is RouteUiState.Found -> {
                ListCell(
                    title = state.route.longName ?: modeName,
                    subtitle = modeName.takeIf { state.route.longName != null },
                    leading = { RouteBadge(state.route) },
                )
                EmptyState(message = stringResource(R.string.kit_line_no_stops_yet))
            }
        }
        DataAttribution(listOf(mode))
    }
}

@ThemePreviews
@Composable
private fun RouteContentPreview() {
    val route = previewRoute("C5", colour = 0xFECB00).copy(longName = "Móstoles-El Soto - Humanes")
    TransporteMadridTheme {
        Surface { RouteContent(route.mode, RouteUiState.Found(route), onBack = {}) }
    }
}
