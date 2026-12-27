package com.vxmad.transport.core.data

import android.util.Log
import com.vxmad.transport.core.common.weather.WeatherForecast
import com.vxmad.transport.core.common.weather.WeatherState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val TAG = "Weather"

/** How often the state changes, so that the hours that have passed go away, or it tries again after a failure. */
private val checkInterval = 5.minutes

/** The service has a limit of requests for all the users, and the weather does not change faster. */
private val requestInterval = 30.minutes

/** Later, what it says about now is not true. */
private val maxAge = 2.hours

/** The weather of Madrid. [fetch] blocks. */
class WeatherRepository(
    private val fetch: () -> WeatherForecast,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private var last: Answer? = null
    private val state = MutableStateFlow<WeatherState>(WeatherState.Loading)
    private val requests = Mutex()

    /** It uses the network while a screen collects it, so collect it only while the screen is visible. */
    val weather: Flow<WeatherState> = state.refreshedEvery(checkInterval, scope) { update(isForced = false) }

    /** Asks for the forecast now. If there is no answer, the last one stays until it is old. */
    suspend fun refresh() = update(isForced = true)

    private suspend fun update(isForced: Boolean) = requests.withLock {
        if (isForced || last.age() >= requestInterval) {
            try {
                last = Answer(withContext(dispatcher) { fetch() }, clock.now())
            } catch (e: IOException) {
                Log.w(TAG, "No forecast", e)
            }
        }
        state.value = last?.takeIf { it.age() <= maxAge }
            ?.let { WeatherState.Loaded(it.forecast, clock.now()) }
            ?: WeatherState.Unavailable
    }

    /** Without a sign, because the user can change the clock of the phone in both directions. */
    private fun Answer?.age(): Duration = if (this == null) Duration.INFINITE else (clock.now() - at).absoluteValue

    private class Answer(val forecast: WeatherForecast, val at: Instant)
}
