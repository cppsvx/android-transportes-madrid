package com.vxmad.transport.transit.kit.favourites

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.departures.DeparturesUiState
import com.vxmad.transport.transit.kit.departures.previewDepartures
import com.vxmad.transport.transit.kit.previewStop
import org.koin.androidx.compose.koinViewModel

/**
 * The favourite stops with their next departures, to put them in a list with other things. The user
 * can drag them to change their order.
 *
 * [listState] must be that of the list.
 */
@Composable
fun rememberFavouriteStops(
    listState: LazyListState,
    onOpenStop: (StopRef) -> Unit,
    viewModel: FavouriteStopsViewModel = koinViewModel(),
): LazyListScope.() -> Unit {
    val favourites by viewModel.state.collectAsStateWithLifecycle()
    return favouriteStopsSection(
        listState = listState,
        favourites = favourites,
        actions = FavouriteStopsActions(
            onOpenStop = onOpenStop,
            onToggleFavourite = viewModel::toggleFavourite,
            onReorder = viewModel::reorder,
            onRefresh = viewModel::refreshDepartures,
        ),
    )
}

/** [favourites] is null until they are read. */
@Composable
internal fun favouriteStopsSection(
    listState: LazyListState,
    favourites: List<FavouriteStop>?,
    actions: FavouriteStopsActions,
): LazyListScope.() -> Unit {
    val reorder = rememberReorderState(listState, favourites.orEmpty().map { it.key })
    return { if (favourites != null) favouriteStops(favourites, reorder, actions) }
}

private fun LazyListScope.favouriteStops(
    favourites: List<FavouriteStop>,
    reorder: ReorderState,
    actions: FavouriteStopsActions,
) {
    item { SectionHeader(stringResource(R.string.kit_favourite_stops)) }
    if (favourites.isEmpty()) {
        item { NoFavourites() }
        return
    }
    if (favourites.any { it.departures?.board?.realTime == RealTimeState.UNAVAILABLE }) {
        item { NoRealTime(actions.onRefresh) }
    }
    val byKey = favourites.associateBy { it.key }
    items(reorder.order.mapNotNull(byKey::get), key = { it.key }) { favourite ->
        FavouriteStopCard(
            favourite = favourite,
            reorder = reorder,
            actions = actions,
            onReorder = { keys -> actions.onReorder(keys.mapNotNull(byKey::get).map { it.ref }) },
            modifier = draggable(favourite.key, reorder),
        )
    }
    item { DataAttribution(favourites.map { it.ref.mode }.distinct()) }
}

/** The dragged item follows the finger above the others, which move to make room for it. */
@Composable
private fun LazyItemScope.draggable(key: String, reorder: ReorderState): Modifier {
    if (reorder.draggedKey != key) return Modifier.animateItem()
    // The gesture would end if the list removed the item because its place is not visible.
    val container = LocalPinnableContainer.current
    DisposableEffect(container) {
        val pinned = container?.pin()
        onDispose { pinned?.release() }
    }
    return Modifier
        .zIndex(1f)
        .graphicsLayer { translationY = reorder.offsetOf(key) }
}

@Composable
private fun NoFavourites() {
    Text(
        text = stringResource(R.string.kit_favourite_stops_none),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun NoRealTime(onRefresh: () -> Unit) {
    WarningBanner(
        message = stringResource(R.string.kit_live_unavailable),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    ) {
        BannerButton(text = stringResource(R.string.kit_departures_refresh), onClick = onRefresh)
    }
}

/** For previews and tests. */
internal fun previewFavourite(
    stop: Stop,
    departures: DeparturesUiState? = previewDepartures(),
    directionId: Int? = null,
) = FavouriteStop(
    ref = StopRef(stop.mode, stop.id),
    stop = Cached(stop, previewDepartures().timetable.copy(mode = stop.mode)),
    directionId = directionId,
    departures = departures,
)

@ThemePreviews
@Composable
private fun FavouriteStopsPreview() {
    val bus = previewFavourite(previewStop(TransportMode.EMT_BUS, "Cibeles", "72"), departures = null)
    FavouritesPreview(
        listOf(
            previewFavourite(previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías")),
            bus.copy(stop = bus.stop.copy(value = null)),
        ),
    )
}

@ThemePreviews
@Composable
private fun OfflineFavouriteStopsPreview() = FavouritesPreview(
    listOf(
        previewFavourite(
            stop = previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías"),
            departures = previewDepartures(RealTimeState.UNAVAILABLE, departures = emptyList()),
        ),
    ),
)

@ThemePreviews
@Composable
private fun NoFavouriteStopsPreview() = FavouritesPreview(emptyList())

@Composable
private fun FavouritesPreview(favourites: List<FavouriteStop>) {
    val listState = rememberLazyListState()
    TransporteMadridTheme {
        Surface {
            val section = favouriteStopsSection(listState, favourites, FavouriteStopsActions({}, {}, {}, {}))
            LazyColumn(state = listState) { section() }
        }
    }
}
