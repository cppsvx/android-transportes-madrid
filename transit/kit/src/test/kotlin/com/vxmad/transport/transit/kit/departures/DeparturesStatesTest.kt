package com.vxmad.transport.transit.kit.departures

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.TransportMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DeparturesStatesTest {
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val states = mutableListOf<DeparturesUiState>()

    /** Real time takes two seconds. */
    private val source = flow {
        emit(cached(RealTimeState.LOADING))
        delay(2.seconds)
        emit(cached(RealTimeState.LIVE))
        delay(10.minutes)
    }

    @Test
    fun `first the timetable, and then real time`() = runTest {
        collectStates()

        runCurrent()
        assertEquals(RealTimeState.LOADING, states.last().board.realTime)

        advanceTimeBy(3.seconds)
        assertEquals(RealTimeState.LIVE, states.last().board.realTime)
        assertTrue(states.none { it.isRefreshing })
    }

    @Test
    fun `while it refreshes, the old real time stays`() = runTest {
        collectStates()
        advanceTimeBy(3.seconds)
        states.clear()

        refreshes.emit(Unit)
        advanceTimeBy(1.seconds)
        assertTrue(states.last().isRefreshing)

        advanceTimeBy(3.seconds)
        assertFalse(states.last().isRefreshing)
        assertEquals(setOf(RealTimeState.LIVE), states.map { it.board.realTime }.toSet())
    }

    @Test
    fun `departures leave the panel as time passes, without new data`() = runTest {
        collectStates()
        advanceTimeBy(3.seconds)
        assertEquals(listOf(1, 5), minutesLeft())

        advanceTimeBy(2.minutes)
        assertEquals(listOf(5), minutesLeft())
    }

    private fun minutesLeft() = states.last().board.directions.flatMap { it.lines }.flatMap { it.departures }
        .map { (it.time - previewNow).inWholeMinutes.toInt() }

    /** The clock follows the virtual time of the test. */
    private fun TestScope.collectStates() {
        val clock = object : Clock {
            override fun now() = previewNow + currentTime.milliseconds
        }
        backgroundScope.launch { departuresStates(source, refreshes, clock).toList(states) }
    }

    private fun cached(realTime: RealTimeState) = Cached(
        LiveDepartures(
            listOf(previewDeparture("C1", "Aeropuerto T4", 1), previewDeparture("C1", "Aeropuerto T4", 5)),
            realTime,
        ),
        FeedStatus(TransportMode.CERCANIAS, previewNow, hasLastUpdateFailed = false, isStale = false),
    )
}
