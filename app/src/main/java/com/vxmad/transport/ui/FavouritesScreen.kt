package com.vxmad.transport.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.R
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.feature.bikes.rememberFavouriteBikes
import com.vxmad.transport.transit.kit.favourites.rememberFavouriteStops

/** The favourite stops, with their next departures, and the favourite bike stations. */
@Composable
fun FavouritesScreen(
    onOpenStop: (StopRef) -> Unit,
    onOpenBikeStation: (BikeStationRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val favouriteStops = rememberFavouriteStops(listState, onOpenStop)
    val favouriteBikes = rememberFavouriteBikes(onOpenBikeStation)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(vertical = Spacing.medium),
    ) {
        item {
            Text(
                text = stringResource(R.string.tab_favourites),
                modifier = Modifier
                    .padding(horizontal = Spacing.medium)
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        favouriteStops()
        favouriteBikes()
    }
}
