package com.vxmad.transport.core.data

import android.util.Log
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertsState
import com.vxmad.transport.core.common.alerts.ModeAlerts
import com.vxmad.transport.core.common.alerts.matchedWith
import com.vxmad.transport.core.network.gtfsrt.AlertFeed
import com.vxmad.transport.core.network.gtfsrt.AlertSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val TAG = "Alerts"

/** An alert says nothing when it ends, so after this time without news nobody knows if it still is. */
internal val maxAlertsAge = 30.minutes

/** The next screen opens before it, so a change of screen does not start again. */
private val stopTimeout = 5.seconds

/** The lines and the stops of a mode, which tell which alerts are of Madrid. */
class LinesAndStops(val routes: List<Route>, val stops: List<Stop>)

/** The service alerts of the operators that publish them. */
class AlertRepository(
    private val sources: Map<TransportMode, AlertSource>,
    private val timetable: (TransportMode) -> Flow<LinesAndStops>,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    private val refreshInterval: Duration = 1.minutes,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val answers = MutableStateFlow(emptyMap<TransportMode, Answer>())
    private val requests = Mutex()

    /**
     * Those of each mode that has them, in the order of the modes. All the screens share it, and it uses
     * the network while any of them collects it, so collect it only while the screen is visible.
     */
    val alerts: Flow<List<ModeAlerts>> = channelFlow {
        launch {
            while (true) {
                refresh()
                delay(refreshInterval)
            }
        }
        combine(sources.keys.sorted().map(::alertsOf)) { it.toList() }.collect { send(it) }
    }
        .distinctUntilChanged()
        .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeout, replayExpiration = refreshInterval), replay = 1)

    /** Asks the operators now. If one does not answer, its last alerts stay until they are [maxAlertsAge] old. */
    suspend fun refresh() = requests.withLock {
        coroutineScope { sources.map { (mode, source) -> async { ask(mode, source) } }.awaitAll() }
        Unit
    }

    private suspend fun ask(mode: TransportMode, source: AlertSource) {
        val feed = try {
            withContext(dispatcher) { source.load() }.also {
                if (!it.isRecent(clock.now())) throw IOException("The alerts are from ${it.timestamp}")
            }
        } catch (e: IOException) {
            Log.w(TAG, "No alerts of $mode", e)
            null
        }
        answers.update { all -> all + (mode to Answer(feed ?: all[mode]?.feed, hasFailed = feed == null)) }
    }

    private fun alertsOf(mode: TransportMode): Flow<ModeAlerts> =
        combine(answers, timetable(mode)) { answers, timetable ->
            alertsOf(mode, answers[mode], timetable, clock.now())
        }

    private fun alertsOf(mode: TransportMode, answer: Answer?, timetable: LinesAndStops, now: Instant): ModeAlerts {
        val feed = answer?.feed?.takeIf { it.isRecent(now) }
        return when {
            timetable.routes.isEmpty() -> ModeAlerts(mode, AlertsState.NO_TIMETABLE)

            feed != null -> ModeAlerts(
                mode = mode,
                state = AlertsState.LOADED,
                alerts = feed.alerts.matchedWith(timetable.routes, timetable.stops, now),
                updatedAt = feed.timestamp,
            )

            answer?.hasFailed == true -> ModeAlerts(mode, AlertsState.UNAVAILABLE)

            // Nobody asked yet, or it was long ago.
            else -> ModeAlerts(mode, AlertsState.LOADING)
        }
    }

    /** The clock of the phone can be wrong in both directions. */
    private fun AlertFeed.isRecent(now: Instant) = (now - timestamp).absoluteValue <= maxAlertsAge

    /** Not a data class: each answer is a new value, so that the alerts that start or end meanwhile are seen. */
    private class Answer(val feed: AlertFeed?, val hasFailed: Boolean)
}
