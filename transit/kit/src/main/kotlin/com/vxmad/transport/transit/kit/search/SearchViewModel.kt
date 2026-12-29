package com.vxmad.transport.transit.kit.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.search.StopSearchIndex
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.data.RecentSearches
import com.vxmad.transport.core.data.StopSearchRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.download
import com.vxmad.transport.transit.kit.downloadAll
import com.vxmad.transport.transit.kit.location.withoutSmallMoves
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Enough to choose from. With more, it is faster to type another letter. */
private const val MAX_RESULTS_PER_MODE = 20

/** How long the user has to stop typing before the search starts. */
private val typingPause = 200.milliseconds

/** A [text] that the user searched for, and the [modes] in which it finds a stop now. */
data class RecentSearch(val text: String, val modes: Set<TransportMode>)

sealed interface SearchUiState {
    /** The stops are being read. */
    data object Loading : SearchUiState

    /** No timetable was downloaded yet, so there is nothing to search. */
    data class NoStops(val download: RefreshState) : SearchUiState

    /** Nothing is typed. */
    data class Recents(val searches: List<RecentSearch>) : SearchUiState

    /** With [near], the stops of each mode go from near to far. */
    data class Results(val query: String, val stops: Map<TransportMode, List<Stop>>, val near: GeoPoint? = null) :
        SearchUiState
}

class SearchViewModel(
    repository: StopSearchRepository,
    private val recents: RecentSearches,
    private val refresher: FeedRefresher,
    private val favouriteRepository: FavouriteRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val place = MutableStateFlow<GeoPoint?>(null)

    val state: StateFlow<SearchUiState> = searchStates(
        query = query,
        place = place,
        index = repository.index,
        recents = recents.texts,
        download = refresher.download(),
        dispatcher = Dispatchers.Default,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SearchUiState.Loading)

    val favourites: StateFlow<Set<Favourite>> =
        favouriteRepository.favourites.map { it.toSet() }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet(),
        )

    fun search(text: String) {
        query.value = text
    }

    /** Puts first the stops that are near [place], or none of them if it is null. */
    fun lookFrom(place: GeoPoint?) {
        this.place.value = place
    }

    fun saveSearch(text: String) {
        viewModelScope.launch { recents.add(text) }
    }

    fun toggleFavourite(stop: Stop) {
        viewModelScope.launch { favouriteRepository.toggle(Favourite.of(stop.ref)) }
    }

    fun downloadStops() = refresher.downloadAll()
}

/** Without the results of the other modes, or the recent searches that only find stops of them. */
internal fun SearchUiState.only(mode: TransportMode): SearchUiState = when (this) {
    is SearchUiState.Recents -> copy(searches = searches.filter { mode in it.modes })
    is SearchUiState.Results -> copy(stops = stops.filterKeys { it == mode })
    SearchUiState.Loading, is SearchUiState.NoStops -> this
}

/** A new [query] cancels the search of the previous one. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
internal fun searchStates(
    query: Flow<String>,
    place: Flow<GeoPoint?>,
    index: Flow<StopSearchIndex>,
    recents: Flow<List<String>>,
    download: Flow<RefreshState>,
    dispatcher: CoroutineDispatcher,
): Flow<SearchUiState> {
    val typed = query.debounce { if (it.isBlank()) Duration.ZERO else typingPause }
    return combine(index, typed, place.withoutSmallMoves(), recents, download, ::SearchInput)
        .mapLatest { it.toState() }
        .flowOn(dispatcher)
}

private class SearchInput(
    val index: StopSearchIndex,
    val query: String,
    val place: GeoPoint?,
    val recents: List<String>,
    val download: RefreshState,
) {
    fun toState(): SearchUiState = when {
        index.isEmpty -> SearchUiState.NoStops(download)
        query.isBlank() -> SearchUiState.Recents(recents.map { RecentSearch(it, modesOf(it)) })
        else -> SearchUiState.Results(query, index.search(query, MAX_RESULTS_PER_MODE, place), place)
    }

    private fun modesOf(text: String): Set<TransportMode> = index.search(text, limitPerMode = 1).keys
}
