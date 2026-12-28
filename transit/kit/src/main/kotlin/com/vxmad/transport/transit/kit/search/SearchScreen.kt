package com.vxmad.transport.transit.kit.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.location.rememberLocation
import com.vxmad.transport.transit.kit.location.rememberLocationAccess
import com.vxmad.transport.transit.kit.location.solve
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewStop
import org.koin.androidx.compose.koinViewModel

/**
 * Finds a stop or station by its name or its number: those of [mode] or, without it, those of any mode.
 * If the app can know where the user is, the nearest ones go first.
 *
 * Without [onShowOnMap] there is no button for the map.
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenStop: (StopRef) -> Unit,
    modifier: Modifier = Modifier,
    mode: TransportMode? = null,
    onShowOnMap: ((StopRef) -> Unit)? = null,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    LaunchedEffect(query.text) { viewModel.search(query.text) }

    Column(modifier = modifier.fillMaxSize().imePadding()) {
        SearchField(
            query = query,
            hint = mode?.let { stringResource(R.string.kit_search_in, stringResource(it.nameRes)) }
                ?: stringResource(R.string.kit_search_hint),
            onQueryChange = { query = it },
            onSearch = { viewModel.saveSearch(query.text) },
            onBack = onBack,
        )
        SearchContent(
            state = if (mode == null) state else state.only(mode),
            favourites = favourites,
            distance = rememberDistance(viewModel, state),
            actions = SearchActions(
                onRecentClick = { query = TextFieldValue(it, selection = TextRange(it.length)) },
                onDownload = viewModel::downloadStops,
                onOpenStop = { stop ->
                    viewModel.saveSearch(stop.name)
                    onOpenStop(stop.ref)
                },
                onToggleFavourite = viewModel::toggleFavourite,
                onShowOnMap = onShowOnMap?.let { show -> { stop -> show(stop.ref) } },
            ),
        )
    }
}

/** Looks for the user while there are results, and gives their place to the [viewModel]. */
@Composable
private fun rememberDistance(viewModel: SearchViewModel, state: SearchUiState): Distance {
    val context = LocalContext.current
    val results = state as? SearchUiState.Results
    val access = rememberLocationAccess()
    val location = rememberLocation(access.permission, isNeeded = results != null)
    var hasAsked by rememberSaveable { mutableStateOf(false) }

    val place = (location as? LocationState.Found)?.location?.place
    val isImpossible = !access.permission.isGranted || location == LocationState.Disabled
    LaunchedEffect(place, isImpossible) {
        // While it is looked for again, the last place is still good.
        if (place != null || isImpossible) viewModel.lookFrom(place)
    }
    return Distance(
        order = distanceOrder(access, location, hasAsked, results?.near),
        actions = DistanceActions(
            onAsk = {
                hasAsked = true
                if (!access.permission.isGranted) access.request()
            },
            onSolve = context::solve,
            onGiveUp = { hasAsked = false },
        ),
    )
}

@Composable
internal fun SearchContent(
    state: SearchUiState,
    favourites: Set<Favourite>,
    distance: Distance,
    actions: SearchActions,
    modifier: Modifier = Modifier,
) {
    // A new search starts at the top, but the user can come back from a stop to the same place.
    val query = (state as? SearchUiState.Results)?.query
    val listState = rememberSaveable(query, saver = LazyListState.Saver) { LazyListState() }
    Column(modifier = modifier.fillMaxSize()) {
        // Out of the list, which is another one for each search.
        if (state is SearchUiState.Results && state.stops.isNotEmpty()) {
            ResultCount(state.stops.values.sumOf { it.size })
        }
        LazyColumn(modifier = Modifier.weight(1f), state = listState) {
            searchItems(state, favourites, distance, actions)
        }
    }
}

private fun LazyListScope.searchItems(
    state: SearchUiState,
    favourites: Set<Favourite>,
    distance: Distance,
    actions: SearchActions,
) {
    when (state) {
        SearchUiState.Loading -> item { LoadingState() }

        is SearchUiState.NoStops -> item { NoStops(state.download, actions.onDownload) }

        is SearchUiState.Recents -> recentSearches(state.searches, actions.onRecentClick)

        is SearchUiState.Results -> if (state.stops.isEmpty()) {
            item { EmptyState(message = stringResource(R.string.kit_search_no_results, state.query)) }
        } else {
            item { DistanceHeader(distance.order, distance.actions) }
            results(state, favourites, actions)
        }
    }
}

private fun LazyListScope.recentSearches(searches: List<String>, onClick: (String) -> Unit) {
    if (searches.isEmpty()) return
    item { SectionHeader(title = stringResource(R.string.kit_search_recent)) }
    items(searches, key = { it }) { text ->
        ListCell(
            title = text,
            leading = { Icon(painterResource(R.drawable.kit_ic_history), contentDescription = null) },
            onClick = { onClick(text) },
        )
    }
}

private fun LazyListScope.results(
    results: SearchUiState.Results,
    favourites: Set<Favourite>,
    actions: SearchActions,
) {
    results.stops.forEach { (mode, stopsOfMode) ->
        item(key = mode.name) { SectionHeader(title = stringResource(mode.nameRes)) }
        items(stopsOfMode, key = { "${mode.name}/${it.id}" }) { stop ->
            StopRow(stop, results.near, isFavourite = Favourite.of(stop.ref) in favourites, actions = actions)
        }
    }
    item { DataAttribution(results.stops.keys) }
}

@ThemePreviews
@Composable
private fun SearchResultsPreview() {
    val stops = listOf(
        previewStop(TransportMode.METRO, "Atocha"),
        previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías"),
        previewStop(TransportMode.EMT_BUS, "Prado - Atocha", code = "81"),
        previewStop(TransportMode.INTERURBAN_BUS, "EST. ATOCHA", "50010", "Avda de la Ciudad de Barcelona 2"),
    )
    SearchPreview(SearchUiState.Results("atocha", stops.groupBy { it.mode }, near = stops.first().place))
}

@ThemePreviews
@Composable
private fun RecentSearchesPreview() = SearchPreview(SearchUiState.Recents(listOf("Atocha", "Plaza de Castilla")))

@ThemePreviews
@Composable
private fun NoResultsPreview() = SearchPreview(SearchUiState.Results("xyz", emptyMap()))

@ThemePreviews
@Composable
private fun NoStopsPreview() = SearchPreview(SearchUiState.NoStops(RefreshState.IDLE))

@Composable
private fun SearchPreview(state: SearchUiState) {
    TransporteMadridTheme {
        Surface {
            SearchContent(
                state = state,
                favourites = setOf(Favourite.of(StopRef(TransportMode.EMT_BUS, "81"))),
                distance = Distance(DistanceOrder.Nearest(isApproximate = false), DistanceActions({}, {}, {})),
                actions = SearchActions({}, {}, {}, {}, onShowOnMap = {}),
            )
        }
    }
}
