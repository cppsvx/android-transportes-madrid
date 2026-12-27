package com.vxmad.transport.core.data

import android.util.Log
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.network.gbfs.BikeFeed
import com.vxmad.transport.core.network.gbfs.BikeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val TAG = "Bikes"

/** Later, someone took the bikes that it says that there are. */
private val maxBikesAge = 10.minutes

/** The bike stations of each operator, with the bikes that they have now. */
class BikeRepository(
    private val sources: Map<BikeSystem, BikeSource>,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    refreshInterval: Duration = 2.minutes,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val answers = MutableStateFlow(emptyMap<BikeSystem, Answer>())
    private val requests = Mutex()

    /**
     * Those of each operator, in the order of the operators. All the screens share it, and it uses the
     * network while any of them collects it, so collect it only while the screen is visible.
     */
    val bikes: Flow<List<SystemBikes>> =
        answers.map { all -> sources.keys.sorted().map { bikesOf(it, all[it]) } }
            .refreshedEvery(refreshInterval, scope, ::refresh)

    /** Asks the operators now. If one does not answer, its last data stays until it is [maxBikesAge] old. */
    suspend fun refresh() = requests.withLock {
        coroutineScope { sources.map { (system, source) -> async { ask(system, source) } }.awaitAll() }
        Unit
    }

    private suspend fun ask(system: BikeSystem, source: BikeSource) {
        val feed = try {
            withContext(dispatcher) { source.load() }.also {
                if (!it.isRecent()) throw IOException("The bikes are from ${it.updatedAt}")
            }
        } catch (e: IOException) {
            Log.w(TAG, "No bikes of $system", e)
            null
        }
        answers.update { all -> all + (system to Answer(feed ?: all[system]?.feed, hasFailed = feed == null)) }
    }

    private fun bikesOf(system: BikeSystem, answer: Answer?): SystemBikes {
        val feed = answer?.feed?.takeIf { it.isRecent() }
        return when {
            feed != null -> SystemBikes(system, BikesState.LOADED, feed.stations, feed.updatedAt)

            answer?.hasFailed == true -> SystemBikes(system, BikesState.UNAVAILABLE)

            // Nobody asked yet, or it was long ago.
            else -> SystemBikes(system, BikesState.LOADING)
        }
    }

    /** The clock of the phone can be wrong in both directions. */
    private fun BikeFeed.isRecent() = (clock.now() - updatedAt).absoluteValue <= maxBikesAge

    /** Not a data class: each answer is a new value, so that data that is too old by now is seen. */
    private class Answer(val feed: BikeFeed?, val hasFailed: Boolean)
}
