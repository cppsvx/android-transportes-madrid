package com.vxmad.transport.feature.bikes

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.FavouriteButton
import org.koin.androidx.compose.koinViewModel

/**
 * The favourite bike stations with what they have now, to put them in a list with other things. If there
 * are none, it adds nothing to the list.
 */
@Composable
fun rememberFavouriteBikes(
    onOpenStation: (BikeStationRef) -> Unit,
    viewModel: FavouriteBikesViewModel = koinViewModel(),
): LazyListScope.() -> Unit {
    val favourites by viewModel.state.collectAsStateWithLifecycle()
    return { favouriteBikes(favourites, onOpenStation, viewModel::toggleFavourite) }
}

internal fun LazyListScope.favouriteBikes(
    favourites: List<FavouriteBikeStation>,
    onOpenStation: (BikeStationRef) -> Unit,
    onToggleFavourite: (BikeStationRef) -> Unit,
) {
    if (favourites.isEmpty()) return
    val systemsByState = favourites.groupBy({ it.state }, { it.ref.system }).mapValues { it.value.distinct() }
    item { SectionHeader(stringResource(R.string.bikes_favourites)) }
    // The names of the stations come with the bikes, so without them there is nothing to show in a row.
    systemsByState[BikesState.UNAVAILABLE]?.let { item { UnavailableSystems(it) } }
    if (BikesState.LOADING in systemsByState) item { Searching() }
    items(favourites.filter { it.state == BikesState.LOADED }, key = { it.key }) { favourite ->
        val station = favourite.station
        if (station != null) {
            BikeStationRow(station.from(null), onClick = { onOpenStation(favourite.ref) }, showSystem = true)
        } else {
            MissingStation(favourite.ref, onRemove = { onToggleFavourite(favourite.ref) })
        }
    }
    systemsByState[BikesState.LOADED]?.let { item { BikesAttribution(it) } }
}

/** Not only the station: the list has other things. */
private val FavouriteBikeStation.key get() = "bikes ${ref.system} ${ref.id}"

@Composable
private fun Searching() {
    Text(
        text = stringResource(R.string.bikes_searching),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Its operator has taken it away. The only thing to do with it is to remove its star. */
@Composable
private fun MissingStation(ref: BikeStationRef, onRemove: () -> Unit) {
    val system = stringResource(ref.system.nameRes)
    ListCell(
        title = system,
        subtitle = stringResource(R.string.bikes_missing),
        trailing = { FavouriteButton(system, isFavourite = true, onToggle = onRemove) },
    )
}

@ThemePreviews
@Composable
private fun FavouriteBikesPreview() {
    val favourites = previewStations().take(2).map { FavouriteBikeStation(it.ref, BikesState.LOADED, it) }
    val missing = favourites.first().run { copy(ref = ref.copy(id = "missing"), station = null) }
    TransporteMadridTheme {
        Surface { LazyColumn { favouriteBikes(favourites + missing, onOpenStation = {}, onToggleFavourite = {}) } }
    }
}
