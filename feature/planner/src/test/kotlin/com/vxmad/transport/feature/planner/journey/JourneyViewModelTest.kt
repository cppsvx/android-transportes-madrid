package com.vxmad.transport.feature.planner.journey

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.planner.LiveItinerary
import com.vxmad.transport.core.common.planner.withUpdates
import com.vxmad.transport.feature.planner.previewItineraries
import com.vxmad.transport.feature.planner.previewTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class JourneyViewModelTest {
    private val itinerary = previewItineraries().first()
    private val planned = LiveItinerary(itinerary.withUpdates(emptyMap()))
    private val answers = MutableSharedFlow<LiveItinerary>()
    private val path = listOf(GeoPoint(40.4, -3.7), GeoPoint(40.5, -3.6))
    private val details = JourneyDetails(follow = { answers }, path = { path })
    private var now = previewTime

    @Before
    fun useTestDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetDispatcher() = Dispatchers.resetMain()

    @Test
    fun `it starts as planned, and each answer has the time when it came`() = runTest(UnconfinedTestDispatcher()) {
        val clock = object : Clock {
            override fun now() = this@JourneyViewModelTest.now
        }
        val viewModel = JourneyViewModel(itinerary, details, clock)
        assertEquals(JourneyUiState(planned, previewTime), viewModel.state.value)

        viewModel.state.launchIn(backgroundScope)
        now += 1.minutes
        val live = planned.copy(realTime = RealTimeState.LIVE, updatedAt = now)
        answers.emit(live)

        assertEquals(JourneyUiState(live, now), viewModel.state.value)
    }

    @Test
    fun `the map has the path of the ride`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = RideMapViewModel(itinerary.rides.first(), details)
        assertEquals(RideMapUiState.Loading, viewModel.state.value)

        viewModel.state.launchIn(backgroundScope)

        assertEquals(RideMapUiState.Found(path), viewModel.state.value)
    }
}
