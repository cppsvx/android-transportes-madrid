package com.vxmad.transport.feature.bikes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.RefreshableContent
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.formatDateAndTime
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Instant
import com.vxmad.transport.transit.kit.R as KitR

/** The stations of the bike sharing systems, with the bikes and the docks that they have now. */
@Composable
fun BikesScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: BikesViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BikesContent(state = state, actions = BikesActions(onBack, viewModel::refresh), modifier = modifier)
}

/** What the user can do with the stations. */
internal class BikesActions(val onBack: () -> Unit, val onRefresh: () -> Unit)

@Composable
internal fun BikesContent(state: BikesUiState?, actions: BikesActions, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.bikes_title), onBack = actions.onBack) {
            IconButton(onClick = actions.onRefresh) {
                Icon(painterResource(KitR.drawable.kit_ic_refresh), stringResource(R.string.bikes_refresh))
            }
        }
        RefreshableContent(state?.isRefreshing == true, actions.onRefresh, Modifier.weight(1f)) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (state == null) {
                    item { LoadingState() }
                } else {
                    state.systems.forEach { stationsOf(it, actions) }
                    item { BikesAttribution(state.systems.map { it.system }) }
                }
            }
        }
    }
}

private fun LazyListScope.stationsOf(bikes: SystemBikes, actions: BikesActions) {
    item { SectionHeader(stringResource(bikes.system.nameRes)) }
    when (bikes.state) {
        BikesState.LOADING -> item { LoadingState() }

        BikesState.UNAVAILABLE -> item { ErrorState(stringResource(R.string.bikes_unavailable), actions.onRefresh) }

        BikesState.LOADED -> {
            item { bikes.updatedAt?.let { UpdatedAt(it) } }
            items(bikes.stations) { BikeStationRow(it) }
        }
    }
}

@Composable
private fun UpdatedAt(time: Instant) {
    Text(
        text = stringResource(R.string.bikes_updated, formatDateAndTime(time)),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** For previews and tests. */
internal fun previewBikes() = SystemBikes(
    system = BikeSystem.BICIMAD,
    state = BikesState.LOADED,
    stations = previewStations(),
    updatedAt = Instant.parse("2026-12-27T11:30:00Z"),
)

@ThemePreviews
@Composable
private fun BikesPreview() = BikesPreview(previewBikes())

@ThemePreviews
@Composable
private fun NoBikesPreview() = BikesPreview(SystemBikes(BikeSystem.BICIMAD, BikesState.UNAVAILABLE))

@Composable
private fun BikesPreview(bikes: SystemBikes) {
    TransporteMadridTheme {
        Surface { BikesContent(BikesUiState(listOf(bikes)), BikesActions({}, {})) }
    }
}
