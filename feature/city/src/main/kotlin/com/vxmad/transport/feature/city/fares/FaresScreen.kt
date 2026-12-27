package com.vxmad.transport.feature.city.fares

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.nameRes

/**
 * The fares of each mode and, for Metro, the ticket that a trip needs. [viewModel] is also of the screen where the
 * user chooses the stations, so it has no default value.
 */
@Composable
fun FaresScreen(
    onBack: () -> Unit,
    onChooseStation: (FareTripEnd) -> Unit,
    viewModel: FaresViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FaresContent(
        state = state,
        actions = FaresActions(
            onBack = onBack,
            onSelectMode = viewModel::select,
            onChooseStation = onChooseStation,
            onOpenPage = LocalContext.current::openPage,
        ),
        modifier = modifier,
    )
}

/** What the user can do with the fares. */
internal class FaresActions(
    val onBack: () -> Unit = {},
    val onSelectMode: (TransportMode) -> Unit = {},
    val onChooseStation: (FareTripEnd) -> Unit = {},
    val onOpenPage: (url: String) -> Unit = {},
)

@Composable
internal fun FaresContent(state: FaresUiState?, actions: FaresActions, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.fares_title), onBack = actions.onBack)
        if (state == null) {
            LoadingState()
            return@Column
        }
        ChipRow(
            labels = TransportMode.entries.map { stringResource(it.nameRes) },
            selectedIndex = state.mode.ordinal,
            onChipClick = { actions.onSelectMode(TransportMode.entries[it]) },
        )
        FaresList(state, actions)
    }
}

@Composable
private fun FaresList(state: FaresUiState, actions: FaresActions) {
    // Each mode starts at the top.
    val listState = rememberSaveable(state.mode, saver = LazyListState.Saver) { LazyListState() }
    LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
        if (state.isOutOfDate) {
            item {
                WarningBanner(
                    message = stringResource(R.string.fares_out_of_date),
                    modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
                )
            }
        }
        state.trip?.let { trip -> item { FareTrip(trip, state.day, actions.onChooseStation) } }
        state.products.groupBy { it.kind }.forEach { (kind, products) ->
            item { SectionHeader(stringResource(kind.nameRes)) }
            items(products) { FareTicket(it, state.day) }
        }
        item { SectionHeader(stringResource(R.string.fares_official)) }
        items(state.products.map { it.source }.distinct()) { OfficialPage(it, actions.onOpenPage) }
        item { DataAttribution(listOf(state.mode)) }
    }
}

@ThemePreviews
@Composable
private fun FaresPreview() {
    TransporteMadridTheme {
        Surface { FaresContent(previewFares(), FaresActions()) }
    }
}
