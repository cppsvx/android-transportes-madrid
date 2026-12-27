package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertCause
import com.vxmad.transport.core.common.alerts.AlertEffect
import com.vxmad.transport.core.common.alerts.AlertPeriod
import com.vxmad.transport.core.common.alerts.AlertTarget
import com.vxmad.transport.core.common.alerts.AlertText
import com.vxmad.transport.core.common.alerts.AlertsState
import com.vxmad.transport.core.common.alerts.ModeAlerts
import com.vxmad.transport.core.common.alerts.ServiceAlert
import com.vxmad.transport.core.network.gtfsrt.AlertFeed
import com.vxmad.transport.core.network.gtfsrt.AlertSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
class AlertRepositoryTest {
    private val clock = TestClock()

    /** Null if there is no connection. */
    private var alerts: List<ServiceAlert>? = emptyList()
    private var feedTime: Instant? = null
    private var requestCount = 0
    private var routes = listOf(Route(TransportMode.CERCANIAS, "10T1", "C1", null, null, null))

    @Test
    fun `the alerts appear and disappear with the feed`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect(repository())
        assertEquals(emptyList<String>(), states.last().ids())

        alerts = listOf(alert("works"), alert("valencia", routeId = "40T1"))
        advanceTimeBy(61.seconds)
        assertEquals(listOf("works"), states.last().ids())
        assertEquals(clock.now, states.last().updatedAt)

        alerts = emptyList()
        advanceTimeBy(61.seconds)
        assertEquals(emptyList<String>(), states.last().ids())
        assertEquals(AlertsState.LOADED, states.last().state)
    }

    @Test
    fun `an alert starts and ends at its time, also if the feed does not change`() =
        runTest(UnconfinedTestDispatcher()) {
            val period = AlertPeriod(clock.now + 1.minutes, clock.now + 2.minutes)
            alerts = listOf(alert("short").copy(periods = listOf(period)))
            feedTime = clock.now
            val states = collect(repository())

            val seen = List(3) {
                states.last().ids().also {
                    clock.now += 1.minutes
                    advanceTimeBy(61.seconds)
                }
            }

            assertEquals(listOf(emptyList(), listOf("short"), emptyList()), seen)
        }

    @Test
    fun `the last alerts survive a loss of connection, but not a long one`() = runTest(UnconfinedTestDispatcher()) {
        alerts = listOf(alert("works"))
        val states = collect(repository())
        alerts = null

        clock.now += 29.minutes
        advanceTimeBy(61.seconds)
        assertEquals(listOf("works"), states.last().ids())

        clock.now += 2.minutes
        advanceTimeBy(61.seconds)
        assertEquals(ModeAlerts(TransportMode.CERCANIAS, AlertsState.UNAVAILABLE), states.last())

        alerts = emptyList()
        advanceTimeBy(61.seconds)
        assertEquals(AlertsState.LOADED, states.last().state)
    }

    @Test
    fun `a feed that nobody updates is not used`() = runTest(UnconfinedTestDispatcher()) {
        alerts = listOf(alert("works"))
        feedTime = clock.now - 31.minutes

        assertEquals(AlertsState.UNAVAILABLE, collect(repository()).last().state)
    }

    @Test
    fun `without a timetable it does not say that there are no alerts`() = runTest(UnconfinedTestDispatcher()) {
        routes = emptyList()
        alerts = listOf(alert("works"))

        assertEquals(AlertsState.NO_TIMETABLE, collect(repository()).last().state)
    }

    @Test
    fun `all the screens share the requests, and without screens there are none`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()
            val screens = List(3) { repository.alerts.launchIn(backgroundScope) }
            assertEquals(1, requestCount)

            advanceTimeBy(61.seconds)
            assertEquals(2, requestCount)

            screens.forEach { it.cancel() }
            advanceTimeBy(10.minutes)
            assertEquals(2, requestCount)
        }

    @Test
    fun `the user can ask for them now`() = runTest(UnconfinedTestDispatcher()) {
        val repository = repository()
        val states = collect(repository)
        alerts = listOf(alert("works"))

        repository.refresh()

        assertEquals(listOf("works"), states.last().ids())
        assertEquals(listOf("works"), repository.alerts.first().single().ids())
    }

    private fun TestScope.repository() = AlertRepository(
        sources = mapOf(
            TransportMode.CERCANIAS to AlertSource {
                requestCount++
                AlertFeed(feedTime ?: clock.now, alerts ?: throw IOException("No connection"))
            },
        ),
        timetable = { flowOf(LinesAndStops(routes, stops = emptyList())) },
        clock = clock,
        dispatcher = Dispatchers.Unconfined,
        refreshInterval = 1.minutes,
        scope = backgroundScope,
    )

    private fun TestScope.collect(repository: AlertRepository): List<ModeAlerts> {
        val states = mutableListOf<ModeAlerts>()
        repository.alerts.onEach { states += it.single() }.launchIn(backgroundScope)
        return states
    }

    private fun ModeAlerts.ids() = alerts.map { it.alert.id }

    private fun alert(id: String, routeId: String = "10T1") = ServiceAlert(
        mode = TransportMode.CERCANIAS,
        id = id,
        cause = AlertCause.UNKNOWN,
        effect = AlertEffect.UNKNOWN,
        periods = emptyList(),
        targets = listOf(AlertTarget(routeId)),
        title = null,
        description = AlertText(id),
        url = null,
    )
}
