package com.vxmad.transport.core.data

import android.util.Log
import com.vxmad.transport.core.common.parking.CarParkDetails
import com.vxmad.transport.core.common.parking.CarParkNow
import com.vxmad.transport.core.common.parking.FreeSpaces
import com.vxmad.transport.core.common.parking.FreeSpacesState
import com.vxmad.transport.core.common.parking.Parking
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.network.parking.CarParkCopy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val TAG = "Parking"

/** Later, other cars took the spaces that it says that there are. */
private val maxFreeSpacesAge = 15.minutes

/**
 * The public car parks. They and their rates are in the [copy] of the app, so they need no connection, and
 * [freeSpaces] gives those of each car park by its id. [details] gives what the service says of a car park at a
 * moment, and it is only for the car park that the user opens: see F18 in docs/DATA_SOURCES.md. They all block.
 */
class ParkingRepository(
    private val copy: () -> CarParkCopy,
    private val freeSpaces: () -> Map<String, FreeSpaces>,
    private val details: (id: String, at: LocalDateTime) -> CarParkDetails,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    refreshInterval: Duration = 2.minutes,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    /** Null until the copy is read. */
    private val answers = MutableStateFlow<Answer?>(null)
    private val requests = Mutex()

    /** Of the car parks that the user opened, by their id. */
    private val opened = MutableStateFlow<Map<String, DatedDetails>>(emptyMap())

    /**
     * All the screens share it, and it uses the network while any of them collects it, so collect it only
     * while the screen is visible.
     */
    val parking: Flow<Parking> =
        combine(answers.filterNotNull(), opened, ::parkingOf).refreshedEvery(refreshInterval, scope, ::refresh)

    /** Asks for the free spaces now. If there is no answer, the last ones stay until they are old. */
    suspend fun refresh() = requests.withLock {
        val saved = answers.value ?: Answer(withContext(dispatcher) { copy() }).also { answers.value = it }
        val answer = try {
            answerInTime(dispatcher) { freeSpaces() }
        } catch (e: IOException) {
            Log.w(TAG, "No free spaces", e)
            null
        }
        answers.update { Answer(saved.copy, answer ?: saved.freeSpaces, hasFailed = answer == null) }
    }

    /** Asks for the rates of the car park [id], once a day. If there is no answer, those of the copy stay. */
    suspend fun refreshDetails(id: String) {
        val now = clock.now().toLocalDateTime(madridTimeZone)
        if (opened.value[id]?.day == now.date) return
        try {
            val answer = answerInTime(dispatcher) { details(id, now) }
            opened.update { it + (id to DatedDetails(answer, now.date)) }
        } catch (e: IOException) {
            Log.w(TAG, "No details of $id", e)
        }
    }

    private fun parkingOf(answer: Answer, opened: Map<String, DatedDetails>): Parking {
        val recent = answer.freeSpaces.orEmpty().filterValues { it.isRecent() }
        return Parking(
            carParks = answer.copy.carParks.map { saved ->
                val new = opened[saved.id]?.takeIf { it.details.rates.isNotEmpty() }
                CarParkNow(
                    carPark = saved.copy(
                        rates = new?.details?.rates ?: saved.rates,
                        hours = new?.details?.hours ?: saved.hours,
                    ),
                    freeSpaces = recent[saved.id],
                    ratesFrom = new?.day ?: answer.copy.checkedOn,
                )
            },
            ratesFrom = answer.copy.checkedOn,
            freeSpaces = when {
                recent.isNotEmpty() -> FreeSpacesState.LOADED

                // An answer in which nobody says anything new is not better than none.
                answer.hasFailed || answer.freeSpaces != null -> FreeSpacesState.UNAVAILABLE

                else -> FreeSpacesState.LOADING
            },
        )
    }

    /** The clock of the phone can be wrong in both directions. */
    private fun FreeSpaces.isRecent() = (clock.now() - at).absoluteValue <= maxFreeSpacesAge

    private class DatedDetails(val details: CarParkDetails, val day: LocalDate)

    /** Not a data class: each answer is a new value, so that data that is too old by now is seen. */
    private class Answer(
        val copy: CarParkCopy,
        /** Null if there was no answer yet. */
        val freeSpaces: Map<String, FreeSpaces>? = null,
        val hasFailed: Boolean = false,
    )
}
