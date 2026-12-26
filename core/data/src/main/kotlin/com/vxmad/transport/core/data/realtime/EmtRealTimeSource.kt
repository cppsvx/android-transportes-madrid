package com.vxmad.transport.core.data.realtime

import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.NightLines
import com.vxmad.transport.core.data.cache.TimetableDao
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.network.emt.EmtArrivalMatcher
import com.vxmad.transport.core.network.emt.EmtProxyClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Older predictions are not shown as live. */
private val maxAge = 2.minutes

/** The buses that EMT expects at a stop, through our proxy (docs/DECISIONS.md, D14). */
internal class EmtRealTimeSource(
    private val client: EmtProxyClient,
    private val dao: TimetableDao,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
    private val nightLines: NightLines = NightLines(dao),
) : RealTimeSource {
    override val mode = TransportMode.EMT_BUS

    /** The proxy keeps the answers for some seconds, so nothing is kept here. */
    override suspend fun liveDepartures(stopId: String, scheduled: List<ScheduledDeparture>): RealTimeAnswer =
        withContext(dispatcher) {
            val answer = client.arrivals(stopId)
            if ((clock.now() - answer.updatedAt).absoluteValue > maxAge) {
                throw IOException("The real time of $mode is from ${answer.updatedAt}")
            }
            val routes = nightLines.toRoutes(mode, dao.observeRoutes(mode).first())
                .associateBy { it.shortName.orEmpty() }
            val departures = EmtArrivalMatcher(routes, madridTimeZone).match(answer.arrivals, scheduled)
            RealTimeAnswer(departures, answer.updatedAt)
        }
}
