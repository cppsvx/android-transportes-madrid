package com.vxmad.transport.transit.kit.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.search.StopSearchIndex
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.data.RecentSearches
import com.vxmad.transport.core.data.StopSearchRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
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
import kotlinx.coroutines.flow.distinctUntilChanged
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

sealed interface SearchUiState {
    /** The stops are being read. */
    data object Loading : SearchUiState

    /** No timetable was downloaded yet, so there is nothing to search. */
    data class NoStops(val isDownloading: Boolean) : SearchUiState

    /** Nothing is typed. */
    data class Recents(val searches: List<String>) : SearchUiState

    data class Results(val query: String, val stops: Map<TransportMode, List<Stop>>) : SearchUiState
}

class SearchViewModel(
    repository: StopSearchRepository,
    private val recents: RecentSearches,
    private val refresher: FeedRefresher,
    private val favouriteRepository: FavouriteRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")

    val state: StateFlow<SearchUiState> =
        searchStates(query, repository.index, recents.texts, isDownloading(), Dispatchers.Default).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SearchUiState.Loading,
        )

    val favourites: StateFlow<Set<Favourite>> =
        favouriteRepository.favourites.map { it.toSet() }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet(),
        )

    fun search(text: String) {
        query.value = text
    }

    fun saveSearch(text: String) {
        viewModelScope.launch { recents.add(text) }
    }

    fun toggleFavourite(stop: Stop) {
        viewModelScope.launch { favouriteRepository.toggle(Favourite.of(stop.ref)) }
    }

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun downloadStops() = TransportMode.entries.forEach(refresher::refreshNow)

    private fun isDownloading(): Flow<Boolean> =
        combine(TransportMode.entries.map(refresher::state)) { states -> RefreshState.RUNNING in states }
            .distinctUntilChanged()
}

/** A new [query] cancels the search of the previous one. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
internal fun searchStates(
    query: Flow<String>,
    index: Flow<StopSearchIndex>,
    recents: Flow<List<String>>,
    isDownloading: Flow<Boolean>,
    dispatcher: CoroutineDispatcher,
): Flow<SearchUiState> {
    val typed = query.debounce { if (it.isBlank()) Duration.ZERO else typingPause }
    return combine(index, typed, recents, isDownloading, ::SearchInput)
        .mapLatest { it.toState() }
        .flowOn(dispatcher)
}

private class SearchInput(
    val index: StopSearchIndex,
    val query: String,
    val recents: List<String>,
    val isDownloading: Boolean,
) {
    fun toState(): SearchUiState = when {
        index.isEmpty -> SearchUiState.NoStops(isDownloading)
        query.isBlank() -> SearchUiState.Recents(recents)
        else -> SearchUiState.Results(query, index.search(query, MAX_RESULTS_PER_MODE))
    }
}
