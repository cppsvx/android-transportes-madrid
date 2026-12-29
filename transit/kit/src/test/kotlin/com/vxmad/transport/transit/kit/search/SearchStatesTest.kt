package com.vxmad.transport.transit.kit.search

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.search.StopSearchIndex
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchStatesTest {
    private val query = MutableStateFlow("")
    private val place = MutableStateFlow<GeoPoint?>(null)
    private val index = MutableStateFlow(index("Sol", "Atocha"))
    private val recents = MutableStateFlow(listOf("Moncloa"))
    private val download = MutableStateFlow(RefreshState.IDLE)
    private val states = mutableListOf<SearchUiState>()

    @Test
    fun `without a text it shows the recent searches at once`() = runTest {
        collectStates()

        assertEquals(SearchUiState.Recents(listOf(RecentSearch("Moncloa", emptySet()))), states.single())
    }

    @Test
    fun `a recent search has the modes in which it finds a stop`() = runTest {
        index.value = StopSearchIndex(
            listOf(
                previewStop(TransportMode.METRO, "Atocha"),
                previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías"),
                previewStop(TransportMode.EMT_BUS, "Cibeles"),
            ),
        )
        recents.value = listOf("Atocha", "Cibeles", "xyz")
        collectStates()

        val expected = listOf(
            RecentSearch("Atocha", setOf(TransportMode.METRO, TransportMode.CERCANIAS)),
            RecentSearch("Cibeles", setOf(TransportMode.EMT_BUS)),
            RecentSearch("xyz", emptySet()),
        )
        assertEquals(SearchUiState.Recents(expected), states.single())
    }

    @Test
    fun `it searches when the user stops typing`() = runTest {
        collectStates()
        listOf("a", "at", "ato").forEach {
            query.value = it
            advanceTimeBy(100)
        }
        assertEquals(1, states.size)

        advanceTimeBy(200)

        assertEquals(listOf("ato" to listOf("Atocha")), results())
    }

    @Test
    fun `clearing the text goes back to the recent searches at once`() = runTest {
        query.value = "sol"
        collectStates()
        advanceTimeBy(300)

        query.value = ""
        runCurrent()

        assertEquals(SearchUiState.Recents(listOf(RecentSearch("Moncloa", emptySet()))), states.last())
    }

    @Test
    fun `stops that arrive later are searched too`() = runTest {
        index.value = index()
        query.value = "sol"
        collectStates()
        advanceTimeBy(300)
        assertEquals(SearchUiState.NoStops(RefreshState.IDLE), states.last())

        download.value = RefreshState.RUNNING
        runCurrent()
        assertEquals(SearchUiState.NoStops(RefreshState.RUNNING), states.last())

        index.value = index("Sol")
        runCurrent()
        assertEquals(listOf("sol" to listOf("Sol")), results())
    }

    @Test
    fun `the results are ordered again when the place is known, and not for each small move`() = runTest {
        val here = GeoPoint(40.4, -3.7)
        index.value = StopSearchIndex(
            listOf(
                previewStop(TransportMode.EMT_BUS, "Alcalá 1").copy(latitude = 40.5),
                previewStop(TransportMode.EMT_BUS, "Alcalá 2"),
            ),
        )
        query.value = "alcala"
        collectStates()
        advanceTimeBy(300)

        place.value = here
        runCurrent()
        place.value = GeoPoint(40.4001, -3.7)
        runCurrent()
        assertEquals(
            listOf("alcala" to listOf("Alcalá 1", "Alcalá 2"), "alcala" to listOf("Alcalá 2", "Alcalá 1")),
            results(),
        )
        assertEquals(here, (states.last() as SearchUiState.Results).near)

        // The user turns the location off.
        place.value = null
        runCurrent()
        assertEquals("alcala" to listOf("Alcalá 1", "Alcalá 2"), results().last())
    }

    private fun TestScope.collectStates() {
        val dispatcher = StandardTestDispatcher(testScheduler)
        backgroundScope.launch {
            searchStates(query, place, index, recents, download, dispatcher).collect { states += it }
        }
        runCurrent()
    }

    private fun results() = states.filterIsInstance<SearchUiState.Results>()
        .map { state -> state.query to state.stops.values.flatten().map { it.name } }

    private fun index(vararg names: String) = StopSearchIndex(names.map { previewStop(TransportMode.METRO, it) })
}
