package com.vxmad.transport.feature.planner

import androidx.lifecycle.SavedStateHandle
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.JourneyAnswer
import com.vxmad.transport.core.common.planner.JourneyPlanner
import com.vxmad.transport.core.common.planner.JourneyQuery
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlannerViewModelTest {
    private val here = GeoPoint(40.417, -3.703)
    private val airport = PlaceChoice.OnMap(GeoPoint(40.49, -3.59))
    private val sol = previewStop(TransportMode.METRO, "Sol")

    private val queries = mutableListOf<JourneyQuery>()
    private var answer = CompletableDeferred<JourneyAnswer>()
    private val statuses = MutableStateFlow(listOf(status(updatedAt = null)))

    @Before
    fun useTestDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetDispatcher() = Dispatchers.resetMain()

    @Test
    fun `the form becomes a query, and its answer becomes the journeys`() {
        val viewModel = viewModel()
        viewModel.choose(JourneyEnd.ORIGIN, PlaceChoice.MyLocation)
        viewModel.choose(JourneyEnd.DESTINATION, airport)

        viewModel.plan(here)
        assertEquals(JourneysUiState.Searching, viewModel.journeys.value)
        answer.complete(JourneyAnswer.Found(previewItineraries()))

        assertEquals(listOf(JourneyQuery(here, GeoPoint(40.49, -3.59), previewTime)), queries)
        assertEquals(JourneysUiState.Found(previewItineraries()), viewModel.journeys.value)
    }

    @Test
    fun `the same journeys are looked for only once, until the user asks again`() {
        val viewModel = completeViewModel()
        answer.complete(JourneyAnswer.Found(emptyList()))

        viewModel.plan(myPlace = null)
        viewModel.plan(myPlace = null)
        assertEquals(1, queries.size)

        viewModel.forgetJourneys()
        viewModel.plan(myPlace = null)
        assertEquals(2, queries.size)
    }

    @Test
    fun `a change of the form stops the search`() {
        val viewModel = completeViewModel()
        viewModel.plan(myPlace = null)

        viewModel.change { swapped() }
        answer.complete(JourneyAnswer.Found(previewItineraries()))

        assertEquals(JourneysUiState.NotPlanned, viewModel.journeys.value)
    }

    @Test
    fun `after the first download it can look for them again`() {
        val viewModel = completeViewModel()
        answer.complete(JourneyAnswer.NoTimetables)
        viewModel.plan(myPlace = null)
        assertEquals(JourneysUiState.NoTimetables, viewModel.journeys.value)

        statuses.value = listOf(status(updatedAt = previewTime))

        assertEquals(JourneysUiState.NotPlanned, viewModel.journeys.value)
    }

    @Test
    fun `a stop that was searched for is an end of the journey`() {
        val viewModel = viewModel()
        var chosen = 0

        viewModel.choose(JourneyEnd.ORIGIN, StopRef(TransportMode.METRO, "gone")) { chosen++ }
        assertEquals(0, chosen)

        viewModel.choose(JourneyEnd.ORIGIN, StopRef(sol.mode, sol.id)) { chosen++ }
        assertEquals(1, chosen)
        assertEquals(PlaceChoice.AtStop(sol), viewModel.form.value.origin)
    }

    @Test
    fun `the form survives the death of the process`() {
        val savedState = SavedStateHandle()
        val form = completeViewModel(savedState).form.value

        assertEquals(form, viewModel(savedState).form.value)
    }

    private fun completeViewModel(savedState: SavedStateHandle = SavedStateHandle()) = viewModel(savedState).apply {
        choose(JourneyEnd.ORIGIN, PlaceChoice.AtStop(sol))
        choose(JourneyEnd.DESTINATION, airport)
    }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) = PlannerViewModel(
        savedState = savedState,
        planner = JourneyPlanner { query ->
            queries += query
            answer.await()
        },
        stops = PlannerStops(
            favourites = flowOf(listOf(sol)),
            accessibleModes = flowOf(emptyList()),
            find = { ref -> sol.takeIf { it.id == ref.id } },
        ),
        timetables = PlannerTimetables(statuses, flowOf(RefreshState.IDLE), download = {}),
        clock = object : Clock {
            override fun now() = previewTime
        },
    )

    private fun status(updatedAt: Instant?) =
        FeedStatus(TransportMode.METRO, updatedAt, hasLastUpdateFailed = false, isStale = false)
}
