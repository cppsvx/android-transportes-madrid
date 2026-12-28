package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.SkyCondition
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.WeatherForecast
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.common.weather.madrid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WeatherRepositoryTest {
    private val clock = TestClock()
    private var isOnline = true
    private var searchCount = 0
    private val requested = mutableListOf<Town>()
    private val requestCount get() = requested.size
    private val toledo = Town("Toledo", GeoPoint(39.858, -4.023), madrid.timeZone)

    @Test
    fun `it has the forecast, and the moment to know which hours are the next ones`() =
        runTest(UnconfinedTestDispatcher()) {
            val states = collect()
            assertEquals(WeatherState.Loaded(madrid, forecast(), clock.now), states.last())

            val answer = forecast()
            pass(5.minutes)

            assertEquals(WeatherState.Loaded(madrid, answer, clock.now), states.last())
            assertEquals(1, requestCount)
        }

    @Test
    fun `it asks again each half an hour`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect()

        repeat(6) { pass(5.minutes) }

        assertEquals(2, requestCount)
        assertEquals(WeatherState.Loaded(madrid, forecast(), clock.now), states.last())
    }

    @Test
    fun `without a connection it is unavailable, and it comes back by itself`() = runTest(UnconfinedTestDispatcher()) {
        isOnline = false
        val states = collect()
        assertEquals(WeatherState.Unavailable(madrid), states.last())

        isOnline = true
        pass(5.minutes)

        assertEquals(WeatherState.Loaded(madrid, forecast(), clock.now), states.last())
    }

    @Test
    fun `the last forecast stays without a connection until it is old`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect()
        val answer = forecast()
        isOnline = false

        pass(2.hours)
        assertEquals(WeatherState.Loaded(madrid, answer, clock.now), states.last())

        pass(5.minutes)
        assertEquals(WeatherState.Unavailable(madrid), states.last())
    }

    @Test
    fun `the user can try again now`() = runTest(UnconfinedTestDispatcher()) {
        isOnline = false
        val repository = repository()
        val states = collect(repository)
        isOnline = true

        repository.refresh()

        assertEquals(WeatherState.Loaded(madrid, forecast(), clock.now), states.last())
    }

    @Test
    fun `it asks for nothing until there is a town`() = runTest(UnconfinedTestDispatcher()) {
        val states = mutableListOf<WeatherState>()
        repository().weather.onEach { states += it }.launchIn(backgroundScope)

        assertEquals(listOf<WeatherState>(WeatherState.Loading(town = null)), states)
        assertEquals(0, requestCount)
    }

    @Test
    fun `it asks for the centre of the town, and not for the place of the user`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()
            val states = collect(repository)

            repository.lookFrom(GeoPoint(39.87, -4.03))

            assertEquals(toledo, states.last().town)
            assertEquals(listOf(madrid, toledo), requested)
        }

    @Test
    fun `a small move does not look for the town again, and out of Spain it is Madrid`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()
            val states = collect(repository)
            repository.lookFrom(GeoPoint(39.87, -4.03))

            repository.lookFrom(GeoPoint(39.871, -4.031))
            assertEquals(1, searchCount)

            repository.lookFrom(GeoPoint(48.86, 2.35))
            assertEquals(madrid, states.last().town)
            // The forecast of Madrid is still recent.
            assertEquals(listOf(madrid, toledo), requested)
        }

    @Test
    fun `a town that is known stays when the location is lost`() = runTest(UnconfinedTestDispatcher()) {
        val repository = repository()
        repository.lookFrom(GeoPoint(39.87, -4.03))

        val states = collect(repository)

        assertEquals(toledo, states.last().town)
        assertEquals(listOf(toledo), requested)
    }

    /** The clock goes first, because the repository reads it when its wait ends. */
    private fun TestScope.pass(time: Duration) {
        clock.now += time
        advanceTimeBy(5.minutes + 1.seconds)
    }

    private fun forecast() =
        WeatherForecast(HourWeather(clock.now, 12.0, SkyCondition.CLEAR, isDaylight = true, null), listOf(), listOf())

    /** Without a location, so it is Madrid. */
    private suspend fun TestScope.collect(repository: WeatherRepository = repository()): List<WeatherState> {
        val states = mutableListOf<WeatherState>()
        repository.weather.onEach { states += it }.launchIn(backgroundScope)
        repository.lookAtMadrid()
        return states
    }

    private fun TestScope.repository() = WeatherRepository(
        fetch = { town ->
            requested += town
            if (isOnline) forecast() else throw IOException("No connection")
        },
        townAt = { place ->
            searchCount++
            toledo.takeIf { place.latitude < 40 }
        },
        clock = clock,
        dispatcher = Dispatchers.Unconfined,
        scope = backgroundScope,
    )
}
