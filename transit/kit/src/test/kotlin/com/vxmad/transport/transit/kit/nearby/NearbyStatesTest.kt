package com.vxmad.transport.transit.kit.nearby

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NearbyStatesTest {
    private val south = GeoPoint(40.40, -3.70)
    private val north = GeoPoint(40.41, -3.70)
    private val place = MutableStateFlow(south)
    private val stops = MutableStateFlow(
        listOf(
            emptyList(),
            (0..9).map { stop(TransportMode.CERCANIAS, latitude = 40.400 + it * 0.001) },
            listOf(stop(TransportMode.EMT_BUS, latitude = 40.405)),
        ),
    )
    private val download = MutableStateFlow(RefreshState.IDLE)
    private val states = mutableListOf<NearbyUiState>()

    @Test
    fun `each mode has its nearest stops, and a mode without stops is not there`() = runTest {
        collectStates()

        val found = states.single() as NearbyUiState.Found
        assertEquals(setOf(TransportMode.CERCANIAS, TransportMode.EMT_BUS), found.stops.keys)
        assertEquals(listOf(40.400, 40.401, 40.402, 40.403, 40.404), latitudes(), 0.00001)
    }

    @Test
    fun `the list changes when the user walks, but not with the error of the location`() = runTest {
        collectStates()

        // 11 metres.
        place.value = GeoPoint(40.4001, -3.70)
        runCurrent()
        assertEquals(1, states.size)

        place.value = north
        runCurrent()
        assertEquals(listOf(40.409, 40.408, 40.407, 40.406, 40.405), latitudes(), 0.00001)
    }

    @Test
    fun `without timetables it says so until they arrive`() = runTest {
        val downloaded = stops.value
        stops.value = listOf(emptyList(), emptyList())
        collectStates()
        download.value = RefreshState.RUNNING
        runCurrent()
        assertEquals(listOf(RefreshState.IDLE, RefreshState.RUNNING).map(NearbyUiState::NoStops), states)

        stops.value = downloaded
        runCurrent()
        assertEquals(5, latitudes().size)
    }

    private fun TestScope.collectStates() {
        val dispatcher = StandardTestDispatcher(testScheduler)
        backgroundScope.launch { nearbyStates(place, stops, download, dispatcher).collect { states += it } }
        runCurrent()
    }

    private fun latitudes() =
        (states.last() as NearbyUiState.Found).stops.getValue(TransportMode.CERCANIAS).map { it.stop.latitude }

    private fun assertEquals(expected: List<Double>, actual: List<Double>, delta: Double) =
        org.junit.Assert.assertArrayEquals(expected.toDoubleArray(), actual.toDoubleArray(), delta)

    private fun stop(mode: TransportMode, latitude: Double): Stop =
        previewStop(mode, "Stop at $latitude").copy(latitude = latitude, longitude = -3.70)
}
