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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.ErrorState
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewStop
import org.koin.androidx.compose.koinViewModel

/**
 * Finds a stop or station of any mode by its name.
 *
 * Without [onShowOnMap] there is no button for the map: it does not exist until F07-T1.
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenStop: (StopRef) -> Unit,
    modifier: Modifier = Modifier,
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
            onQueryChange = { query = it },
            onSearch = { viewModel.saveSearch(query.text) },
            onBack = onBack,
        )
        SearchContent(
            state = state,
            favourites = favourites,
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

@Composable
internal fun SearchContent(
    state: SearchUiState,
    favourites: Set<Favourite>,
    actions: SearchActions,
    modifier: Modifier = Modifier,
) {
    // A new search starts at the top, but the user can come back from a stop to the same place.
    val query = (state as? SearchUiState.Results)?.query
    val listState = rememberSaveable(query, saver = LazyListState.Saver) { LazyListState() }
    LazyColumn(modifier = modifier.fillMaxSize(), state = listState) {
        when (state) {
            SearchUiState.Loading -> item { LoadingState() }

            is SearchUiState.NoStops -> item { NoStops(state.isDownloading, actions.onDownload) }

            is SearchUiState.Recents -> recentSearches(state.searches, actions.onRecentClick)

            is SearchUiState.Results -> if (state.stops.isEmpty()) {
                item { EmptyState(message = stringResource(R.string.kit_search_no_results, state.query)) }
            } else {
                results(state.stops, favourites, actions)
            }
        }
    }
}

@Composable
private fun NoStops(isDownloading: Boolean, onDownload: () -> Unit) {
    if (isDownloading) {
        Column {
            LoadingState()
            EmptyState(message = stringResource(R.string.kit_search_downloading))
        }
    } else {
        ErrorState(message = stringResource(R.string.kit_search_no_stops), onRetry = onDownload)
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
    stops: Map<TransportMode, List<Stop>>,
    favourites: Set<Favourite>,
    actions: SearchActions,
) {
    stops.forEach { (mode, stopsOfMode) ->
        item(key = mode.name) { SectionHeader(title = stringResource(mode.nameRes)) }
        items(stopsOfMode, key = { "${mode.name}/${it.id}" }) { stop ->
            StopRow(stop, isFavourite = Favourite.of(stop.ref) in favourites, actions = actions)
        }
    }
    item { DataAttribution(stops.keys) }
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
    SearchPreview(SearchUiState.Results("atocha", stops.groupBy { it.mode }))
}

@ThemePreviews
@Composable
private fun RecentSearchesPreview() = SearchPreview(SearchUiState.Recents(listOf("Atocha", "Plaza de Castilla")))

@ThemePreviews
@Composable
private fun NoResultsPreview() = SearchPreview(SearchUiState.Results("xyz", emptyMap()))

@ThemePreviews
@Composable
private fun NoStopsPreview() = SearchPreview(SearchUiState.NoStops(isDownloading = false))

@Composable
private fun SearchPreview(state: SearchUiState) {
    TransporteMadridTheme {
        Surface {
            SearchContent(
                state = state,
                favourites = setOf(Favourite.of(StopRef(TransportMode.EMT_BUS, "81"))),
                actions = SearchActions({}, {}, {}, {}, onShowOnMap = {}),
            )
        }
    }
}
