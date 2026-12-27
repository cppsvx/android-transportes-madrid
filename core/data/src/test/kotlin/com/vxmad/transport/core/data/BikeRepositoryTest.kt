package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeAvailability
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.BikesState.LOADING
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.network.gbfs.BikeFeed
import com.vxmad.transport.core.network.gbfs.BikeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BikeRepositoryTest {
    private val clock = TestClock()

    /** Null if there is no connection. */
    private var bikes: Int? = 5
    private var feedTime: Instant? = null
    private var requestCount = 0

    @Test
    fun `the bikes change every few minutes while a screen is open`() = runTest(UnconfinedTestDispatcher()) {
        val repository = repository()
        val screens = List(2) { repository.bikes.launchIn(backgroundScope) }
        val states = collect(repository)
        assertEquals(5, states.last().bikes())
        assertEquals(clock.now, states.last().updatedAt)

        bikes = 4
        advanceTimeBy(121.seconds)
        assertEquals(4, states.last().bikes())
        assertEquals(2, requestCount)

        screens.forEach { it.cancel() }
        advanceTimeBy(121.seconds)
        assertEquals(3, requestCount)
    }

    @Test
    fun `without screens it does not use the network`() = runTest(UnconfinedTestDispatcher()) {
        val screen = repository().bikes.launchIn(backgroundScope)
        screen.cancel()

        advanceTimeBy(10.minutes)

        assertEquals(1, requestCount)
    }

    @Test
    fun `the last bikes survive a loss of connection, but not a long one`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect(repository())
        bikes = null

        clock.now += 9.minutes
        advanceTimeBy(121.seconds)
        assertEquals(5, states.last().bikes())

        clock.now += 2.minutes
        advanceTimeBy(121.seconds)
        assertEquals(SystemBikes(BikeSystem.BICIMAD, BikesState.UNAVAILABLE), states.last())

        bikes = 1
        advanceTimeBy(121.seconds)
        assertEquals(1, states.last().bikes())
    }

    @Test
    fun `a feed that nobody updates is not used`() = runTest(UnconfinedTestDispatcher()) {
        feedTime = clock.now - 11.minutes

        assertEquals(BikesState.UNAVAILABLE, collect(repository()).last().state)
    }

    @Test
    fun `the user can ask for them now`() = runTest(UnconfinedTestDispatcher()) {
        val repository = repository()
        val states = collect(repository)
        bikes = 9

        repository.refresh()

        assertEquals(9, states.last().bikes())
    }

    @Test
    fun `an operator that does not answer does not hide the others`() = runTest(UnconfinedTestDispatcher()) {
        val sources = mapOf(BikeSystem.BICIMAD to bicimad, BikeSystem.BIBO to BikeSource { throw IOException() })

        val (bicimad, bibo) = repository(sources).bikes.first { systems -> systems.none { it.state == LOADING } }

        assertEquals(5, bicimad.bikes())
        assertEquals(SystemBikes(BikeSystem.BIBO, BikesState.UNAVAILABLE), bibo)
    }

    private val bicimad = BikeSource {
        requestCount++
        val station = station(bikes ?: throw IOException("No connection"))
        BikeFeed(feedTime ?: clock.now, listOf(station))
    }

    private fun TestScope.repository(
        sources: Map<BikeSystem, BikeSource> = mapOf(BikeSystem.BICIMAD to bicimad),
    ) = BikeRepository(
        sources = sources,
        clock = clock,
        dispatcher = Dispatchers.Unconfined,
        refreshInterval = 2.minutes,
        scope = backgroundScope,
    )

    private fun TestScope.collect(repository: BikeRepository): List<SystemBikes> {
        val states = mutableListOf<SystemBikes>()
        repository.bikes.onEach { states += it.single() }.launchIn(backgroundScope)
        return states
    }

    private fun SystemBikes.bikes() = stations.single().availability?.bikes

    private fun station(bikes: Int) = GenericBikeStation(
        ref = BikeStationRef(BikeSystem.BICIMAD, "1406"),
        name = "2 - Metro Callao",
        address = null,
        place = GeoPoint(40.4204, -3.7057),
        availability = BikeAvailability(bikes, docks = 8, canTake = true, canLeave = true),
    )
}
