package com.vxmad.transport.core.data

import android.util.Log
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.WeatherForecast
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.common.weather.madrid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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

/** Between two towns, the error of the location must not change the weather all the time. */
private const val MIN_MOVE_METRES = 500

/**
 * The weather of the town where the user is. It is unknown until [lookFrom] or [lookAtMadrid]. [fetch] and [townAt]
 * block, and [townAt] is null out of Spain. Only the town goes to the network, and never the place of the user.
 */
class WeatherRepository(
    private val fetch: (Town) -> WeatherForecast,
    private val townAt: (GeoPoint) -> Town?,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val answers = mutableMapOf<Town, Answer>()
    private val state = MutableStateFlow<WeatherState>(WeatherState.Loading(town = null))
    private val requests = Mutex()
    private var lastPlace: GeoPoint? = null
    private val searches = Mutex()

    /** It uses the network while a screen collects it, so collect it only while the screen is visible. */
    val weather: Flow<WeatherState> = state.refreshedEvery(checkInterval, scope) { update(isForced = false) }

    /** Changes to the town of [place], or to Madrid out of Spain. */
    suspend fun lookFrom(place: GeoPoint) {
        val town = searches.withLock {
            if (lastPlace.isNear(place)) return
            withContext(dispatcher) { townAt(place) ?: madrid }.also { lastPlace = place }
        }
        show(town)
    }

    /** For when it is not possible to know where the user is. A town that is already known stays. */
    suspend fun lookAtMadrid() {
        if (state.value.town == null) show(madrid)
    }

    private suspend fun show(town: Town) {
        if (state.value.town == town) return
        state.value = WeatherState.Loading(town)
        update(isForced = false)
    }

    /** Asks for the forecast now. If there is no answer, the last one stays until it is old. */
    suspend fun refresh() = update(isForced = true)

    private suspend fun update(isForced: Boolean) = requests.withLock {
        val town = state.value.town ?: return@withLock
        if (isForced || answers[town].age() >= requestInterval) {
            try {
                answers[town] = Answer(answerInTime(dispatcher) { fetch(town) }, clock.now())
            } catch (e: IOException) {
                Log.w(TAG, "No forecast", e)
            }
        }
        answers.values.removeAll { it.age() > maxAge }
        val new = answers[town]?.let { WeatherState.Loaded(town, it.forecast, clock.now()) }
            ?: WeatherState.Unavailable(town)
        // The user can be in another town since the request started, and that one has its own.
        state.update { if (it.town == town) new else it }
    }

    private fun GeoPoint?.isNear(place: GeoPoint) = this != null && metresTo(place) < MIN_MOVE_METRES

    /** Without a sign, because the user can change the clock of the phone in both directions. */
    private fun Answer?.age(): Duration = if (this == null) Duration.INFINITE else (clock.now() - at).absoluteValue

    private class Answer(val forecast: WeatherForecast, val at: Instant)
}
