package com.vxmad.transport.core.data.realtime

import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.cache.TimetableDao
import com.vxmad.transport.core.data.toRoute
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.core.network.gtfs.GtfsStopTime
import com.vxmad.transport.core.network.gtfs.GtfsTime
import com.vxmad.transport.core.network.gtfs.GtfsTripTimes
import com.vxmad.transport.core.network.gtfsrt.LiveTimetable
import com.vxmad.transport.core.network.gtfsrt.RealTimeFeed
import com.vxmad.transport.core.network.gtfsrt.TripStatus
import com.vxmad.transport.core.network.gtfsrt.TripUpdateFeed
import com.vxmad.transport.core.network.gtfsrt.TripUpdateMatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A feed is not asked for again before this time. */
private val minInterval = 20.seconds

/** Older predictions are not shown as live. */
private val maxAge = 5.minutes

/** The trip updates of a GTFS-RT feed, matched with the timetable that is saved on the phone. */
internal class GtfsRealTimeSource(
    override val mode: TransportMode,
    private val updates: TripUpdateFeed,
    private val dao: TimetableDao,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) : RealTimeSource {
    /** The feed has every stop, so several screens can share one download. */
    private val mutex = Mutex()
    private var lastFeed: RealTimeFeed? = null
    private var lastRequest = Instant.DISTANT_PAST

    override suspend fun liveDepartures(stopId: String, scheduled: List<ScheduledDeparture>): RealTimeAnswer {
        val feed = currentFeed()
        val timetable = readTimetable(feed, scheduled)
        return withContext(dispatcher) {
            val matcher = TripUpdateMatcher(feed, timetable, madridTimeZone, updates::tripKey)
            RealTimeAnswer(matcher.match(stopId, scheduled), feed.timestamp)
        }
    }

    private suspend fun currentFeed(): RealTimeFeed = mutex.withLock {
        val now = clock.now()
        // The clock of the phone can go back.
        if (now - lastRequest !in 0.seconds..<minInterval) {
            // The time is saved only after an answer: a request that is cancelled does not count.
            try {
                lastFeed = withContext(dispatcher) { updates.load() }
                lastRequest = now
            } catch (e: IOException) {
                lastRequest = now
                if (lastFeed?.isRecent() != true) throw e
            }
        }
        lastFeed?.takeIf { it.isRecent() } ?: throw IOException("The real time of $mode is from ${lastFeed?.timestamp}")
    }

    private fun RealTimeFeed.isRecent() = (clock.now() - timestamp).absoluteValue <= maxAge

    private suspend fun readTimetable(feed: RealTimeFeed, scheduled: List<ScheduledDeparture>): LiveTimetable {
        val liveTrips = feed.trips.mapTo(HashSet()) { updates.tripKey(it.tripId) }
        val tripIds = scheduled.map { it.tripId }.filter { updates.tripKey(it) in liveTrips }.toSet()
        val hasAddedTrips = feed.trips.any { it.status == TripStatus.ADDED }
        return LiveTimetable(
            tripTimes = if (tripIds.isEmpty()) emptyMap() else readTripTimes(tripIds),
            routes = if (hasAddedTrips) readRoutes() else emptyMap(),
            stopNames = if (hasAddedTrips) readStopNames() else emptyMap(),
        )
    }

    private suspend fun readTripTimes(tripIds: Set<String>): Map<String, GtfsTripTimes> =
        dao.findTripStops(mode, tripIds).groupBy { it.tripId }.mapValues { (tripId, stops) ->
            GtfsTripTimes(
                tripId = tripId,
                stopTimes = stops.map {
                    GtfsStopTime(
                        stopId = it.stopId,
                        sequence = it.sequence,
                        arrival = it.arrival?.let(::GtfsTime),
                        departure = it.departure?.let(::GtfsTime),
                        isPickupAllowed = true,
                    )
                },
            )
        }

    private suspend fun readRoutes() = dao.observeRoutes(mode).first().associate { it.routeId to it.toRoute(mode) }

    private suspend fun readStopNames() = dao.observeStops(mode).first().associate { it.stopId to it.name }
}
