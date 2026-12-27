package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.SkyCondition
import com.vxmad.transport.core.common.weather.WeatherForecast
import com.vxmad.transport.core.common.weather.WeatherState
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
    private var requestCount = 0

    @Test
    fun `it has the forecast, and the moment to know which hours are the next ones`() =
        runTest(UnconfinedTestDispatcher()) {
            val states = collect()
            assertEquals(WeatherState.Loaded(forecast(), clock.now), states.last())

            val answer = forecast()
            pass(5.minutes)

            assertEquals(WeatherState.Loaded(answer, clock.now), states.last())
            assertEquals(1, requestCount)
        }

    @Test
    fun `it asks again each half an hour`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect()

        repeat(6) { pass(5.minutes) }

        assertEquals(2, requestCount)
        assertEquals(WeatherState.Loaded(forecast(), clock.now), states.last())
    }

    @Test
    fun `without a connection it is unavailable, and it comes back by itself`() = runTest(UnconfinedTestDispatcher()) {
        isOnline = false
        val states = collect()
        assertEquals(WeatherState.Unavailable, states.last())

        isOnline = true
        pass(5.minutes)

        assertEquals(WeatherState.Loaded(forecast(), clock.now), states.last())
    }

    @Test
    fun `the last forecast stays without a connection until it is old`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect()
        val answer = forecast()
        isOnline = false

        pass(2.hours)
        assertEquals(WeatherState.Loaded(answer, clock.now), states.last())

        pass(5.minutes)
        assertEquals(WeatherState.Unavailable, states.last())
    }

    @Test
    fun `the user can try again now`() = runTest(UnconfinedTestDispatcher()) {
        isOnline = false
        val repository = repository()
        val states = collect(repository)
        isOnline = true

        repository.refresh()

        assertEquals(WeatherState.Loaded(forecast(), clock.now), states.last())
    }

    /** The clock goes first, because the repository reads it when its wait ends. */
    private fun TestScope.pass(time: Duration) {
        clock.now += time
        advanceTimeBy(5.minutes + 1.seconds)
    }

    private fun forecast() =
        WeatherForecast(HourWeather(clock.now, 12.0, SkyCondition.CLEAR, isDaylight = true, null), listOf(), listOf())

    private fun TestScope.collect(repository: WeatherRepository = repository()): List<WeatherState> {
        val states = mutableListOf<WeatherState>()
        repository.weather.onEach { states += it }.launchIn(backgroundScope)
        return states
    }

    private fun TestScope.repository() = WeatherRepository(
        fetch = {
            requestCount++
            if (isOnline) forecast() else throw IOException("No connection")
        },
        clock = clock,
        dispatcher = Dispatchers.Unconfined,
        scope = backgroundScope,
    )
}
