package com.vxmad.transport.core.data

import android.util.Log
import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.realtime.RealTimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val TAG = "LiveDepartures"

/** How late a departure can be and still be found. */
private val maxDelay = 2.hours

/** The next departures from a stop, with real time where the operator gives it. */
class LiveDepartureRepository(
    private val timetable: DepartureRepository,
    sources: List<RealTimeSource>,
    private val clock: Clock,
    private val refreshInterval: Duration = 30.seconds,
) {
    private val sources = sources.associateBy { it.mode }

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

    private suspend fun withRealTime(
        source: RealTimeSource?,
        stopId: String,
        scheduled: List<ScheduledDeparture>,
        period: OpenEndRange<Instant>,
    ): LiveDepartures {
        if (source == null) return withoutRealTime(scheduled, RealTimeState.UNSUPPORTED, period)
        return try {
            val answer = source.liveDepartures(stopId, scheduled)
            LiveDepartures(answer.departures.during(period), RealTimeState.LIVE, answer.updatedAt)
        } catch (e: IOException) {
            Log.w(TAG, "No real time of ${source.mode}", e)
            withoutRealTime(scheduled, RealTimeState.UNAVAILABLE, period)
        }
    }

    private fun withoutRealTime(
        scheduled: List<ScheduledDeparture>,
        state: RealTimeState,
        period: OpenEndRange<Instant>,
    ) = LiveDepartures(scheduled.map(LiveDeparture::of).during(period), state)

    private fun List<LiveDeparture>.during(period: OpenEndRange<Instant>) =
        filter { it.time in period }.sortedBy { it.time }
}
