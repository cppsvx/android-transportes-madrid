package com.vxmad.transport.transit.kit.search

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.search.StopSearchIndex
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
    private val index = MutableStateFlow(index("Sol", "Atocha"))
    private val recents = MutableStateFlow(listOf("Moncloa"))
    private val isDownloading = MutableStateFlow(false)
    private val states = mutableListOf<SearchUiState>()

    @Test
    fun `without a text it shows the recent searches at once`() = runTest {
        collectStates()

        assertEquals(SearchUiState.Recents(listOf("Moncloa")), states.single())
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

        assertEquals(SearchUiState.Recents(listOf("Moncloa")), states.last())
    }

    @Test
    fun `stops that arrive later are searched too`() = runTest {
        index.value = index()
        query.value = "sol"
        collectStates()
        advanceTimeBy(300)
        assertEquals(SearchUiState.NoStops(isDownloading = false), states.last())

        isDownloading.value = true
        runCurrent()
        assertEquals(SearchUiState.NoStops(isDownloading = true), states.last())

        index.value = index("Sol")
        runCurrent()
        assertEquals(listOf("sol" to listOf("Sol")), results())
    }

    private fun TestScope.collectStates() {
        val dispatcher = StandardTestDispatcher(testScheduler)
        backgroundScope.launch {
            searchStates(query, index, recents, isDownloading, dispatcher).collect { states += it }
        }
        runCurrent()
    }

    private fun results() = states.filterIsInstance<SearchUiState.Results>()
        .map { state -> state.query to state.stops.values.flatten().map { it.name } }

    private fun index(vararg names: String) = StopSearchIndex(names.map { previewStop(TransportMode.METRO, it) })
}
