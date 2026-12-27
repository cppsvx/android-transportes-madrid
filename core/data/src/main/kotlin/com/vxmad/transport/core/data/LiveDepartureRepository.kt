package com.vxmad.transport.core.data

import android.util.Log
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.realtime.RealTimeAnswer
import com.vxmad.transport.core.data.realtime.RealTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val TAG = "LiveDepartures"

/** How late a departure can be and still be found. */
private val maxDelay = 2.hours

/** Predictions older than this are never shown as live, in any mode. Renfe makes new ones every 20 seconds. */
internal val maxLiveAge = 3.minutes

/** A trip at one of its stops. */
class CallOfTrip(val stopId: String, val departure: ScheduledDeparture)

/**
 * The next departures from a stop, with real time where the operator gives it.
 *
 * If a source stops working, its last predictions are live until they are [maxLiveAge] old at most,
 * and then there is only the timetable.
 */
class LiveDepartureRepository(
    private val timetable: DepartureRepository,
    sources: List<RealTimeSource>,
    private val clock: Clock,
    private val refreshInterval: Duration = 30.seconds,
    private val answerTimeout: Duration = 15.seconds,
) {
    private val sources = sources.associateBy { it.mode }

    /** An answer is on the screen until the next one, which can take all this time to arrive or fail. */
    private val maxAnswerAge = maxLiveAge - refreshInterval - answerTimeout

    /** A request that blocks its thread cannot be stopped, so it runs where nobody has to wait for it. */
    private val requests = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * What leaves from now until [duration] later. It gives the timetable at once, and then a new
     * value every [refreshInterval], also without real time, because the time passes. A timetable
     * that is updated meanwhile appears in the next value.
     *
     * It uses the network while it is collected, so collect it only while the screen is visible.
     */
    fun departures(mode: TransportMode, stopId: String, duration: Duration): Flow<Cached<LiveDepartures>> = flow {
        val source = sources[mode]
        var isFirst = true
        while (true) {
            val now = clock.now()
            val period = now..<now + duration
            val scheduled = timetable.departures(mode, stopId, now - maxDelay, maxDelay + duration).first()
            if (isFirst && source != null) {
                emit(Cached(withoutRealTime(scheduled.value, RealTimeState.LOADING, period), scheduled.status))
            }
            isFirst = false
            emit(Cached(withRealTime(source, stopId, scheduled.value, period), scheduled.status))
            delay(refreshInterval)
        }
    }

    fun hasRealTime(mode: TransportMode): Boolean = mode in sources

    /**
     * What is known now of one trip at some of its stops, also at those where it was already. A stop is
     * missing if nothing is known.
     *
     * Throws an [IOException] if there is no real time now.
     */
    suspend fun trip(mode: TransportMode, calls: List<CallOfTrip>): RealTimeAnswer {
        val source = sources[mode] ?: throw IOException("$mode has no real time")
        val answers = if (source.knowsTrips) {
            listOf(source.freshAnswer(calls.first().stopId, calls.map { it.departure }))
        } else {
            // Each stop is a request, and where the user gets on and off is what matters.
            setOf(calls.first(), calls.last()).map { call ->
                source.freshAnswer(call.stopId, scheduledAround(mode, call))
            }
        }
        val trips = calls.mapTo(HashSet()) { it.departure.run { Triple(tripId, serviceDay, stopSequence) } }
        return RealTimeAnswer(
            departures = answers.flatMap { it.departures }
                .filter { Triple(it.tripId, it.serviceDay, it.stopSequence) in trips }
                .filter { it.predicted != null || it.isCancelled },
            updatedAt = answers.minOf { it.updatedAt },
        )
    }

    private suspend fun scheduledAround(mode: TransportMode, call: CallOfTrip): List<ScheduledDeparture> {
        val from = clock.now() - maxDelay
        val duration = maxOf(call.departure.time - from, maxDelay) + maxDelay
        return timetable.departures(mode, call.stopId, from, duration).first().value
    }

    private suspend fun withRealTime(
        source: RealTimeSource?,
        stopId: String,
        scheduled: List<ScheduledDeparture>,
        period: OpenEndRange<Instant>,
    ): LiveDepartures {
        if (source == null) return withoutRealTime(scheduled, RealTimeState.UNSUPPORTED, period)
        return try {
            val answer = source.freshAnswer(stopId, scheduled)
            LiveDepartures(answer.departures.during(period), RealTimeState.LIVE, answer.updatedAt)
        } catch (e: IOException) {
            Log.w(TAG, "No real time of ${source.mode}", e)
            withoutRealTime(scheduled, RealTimeState.UNAVAILABLE, period)
        }
    }

    /** Throws an [IOException] if the answer is too old or does not arrive in time. */
    private suspend fun RealTimeSource.freshAnswer(
        stopId: String,
        scheduled: List<ScheduledDeparture>,
    ): RealTimeAnswer {
        val request = requests.async { liveDepartures(stopId, scheduled) }
        val answer = try {
            withTimeoutOrNull(answerTimeout) { request.await() }
        } finally {
            request.cancel()
        } ?: throw IOException("No answer in $answerTimeout")
        // The clock of the phone can be wrong in both directions.
        if ((clock.now() - answer.updatedAt).absoluteValue > maxAnswerAge) {
            throw IOException("The predictions are from ${answer.updatedAt}")
        }
        return answer
    }

    private fun withoutRealTime(
        scheduled: List<ScheduledDeparture>,
        state: RealTimeState,
        period: OpenEndRange<Instant>,
    ) = LiveDepartures(scheduled.map(LiveDeparture::of).during(period), state)

    private fun List<LiveDeparture>.during(period: OpenEndRange<Instant>) =
        filter { it.time in period }.sortedBy { it.time }
}
