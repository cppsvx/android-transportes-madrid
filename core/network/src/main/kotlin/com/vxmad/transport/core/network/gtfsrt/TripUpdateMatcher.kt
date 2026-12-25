package com.vxmad.transport.core.network.gtfsrt

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.ScheduledDeparture
import com.vxmad.transport.core.network.gtfs.GtfsStopTime
import com.vxmad.transport.core.network.gtfs.GtfsTime
import com.vxmad.transport.core.network.gtfs.GtfsTripTimes
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Until this time of the night, trips belong to the day before. */
private val startOfService = 4.hours

/** A prediction that is further than this from the timetable is about the same trip on another day. */
private val maxDifference = 12.hours

/** What [TripUpdateMatcher] needs to know, apart from the departures themselves. */
class LiveTimetable(
    /** All the stops of the trips that have an update, by `trip_id`. */
    val tripTimes: Map<String, GtfsTripTimes>,
    /** By `route_id`. Only the added trips use it. */
    val routes: Map<String, Route>,
    /** By `stop_id`. Only the added trips use it. */
    val stopNames: Map<String, String>,
)

/**
 * Joins the departures of the timetable with the updates of [feed], by `trip_id`.
 *
 * The delay at a stop applies to the next ones until another stop says something else, as GTFS-RT
 * defines. Trips of `frequencies.txt` are not supported, because all their runs have one `trip_id`.
 */
class TripUpdateMatcher(
    private val feed: RealTimeFeed,
    private val timetable: LiveTimetable,
    private val zone: TimeZone,
    /** See [TripUpdateFeed.tripKey]. */
    private val tripKey: (tripId: String) -> String = { it },
) {
    private val updates = feed.trips.groupBy { tripKey(it.tripId) }

    /** For the updates that do not say their day. */
    private val currentServiceDay = (feed.timestamp - startOfService).toLocalDateTime(zone).date

    /** Returns every departure in [scheduled], and those of the added trips that stop at [stopId]. */
    fun match(stopId: String, scheduled: List<ScheduledDeparture>): List<LiveDeparture> {
        val scheduledTrips = scheduled.mapTo(HashSet()) { tripKey(it.tripId) }
        val added = feed.trips
            .filter { it.status == TripStatus.ADDED && tripKey(it.tripId) !in scheduledTrips }
            .mapNotNull { it.toDeparture(stopId) }
        return (scheduled.map(::withRealTime) + added).sortedBy { it.time }
    }

    private fun withRealTime(departure: ScheduledDeparture): LiveDeparture {
        val unknown = LiveDeparture.of(departure)
        val stopTimes = timetable.tripTimes[departure.tripId]?.stopTimes.orEmpty()
        val position = stopTimes.indexOfFirst { it.sequence == departure.stopSequence }
        val trip = updates[tripKey(departure.tripId)].orEmpty()
            .map { TripProgress(it, stopTimes, departure.serviceDay) }
            .find { it.isSameDay() }
        return when {
            trip == null || position < 0 -> unknown
            trip.isCancelledAt(position) -> unknown.copy(isCancelled = true)
            else -> unknown.copy(predicted = trip.delayAt(position)?.let { departure.time + it })
        }
    }

    /** Null if the trip does not stop at [stopId], or ends there. */
    private fun TripUpdate.toDeparture(stopId: String): LiveDeparture? {
        // With only one stop, the last one is not known.
        val boardableStops = if (stops.size > 1) stops.dropLast(1) else stops
        val time = boardableStops.find { it.stopId == stopId && it.status == StopStatus.SCHEDULED }
            ?.run { departure?.time ?: arrival?.time }
            ?: return null
        return LiveDeparture(
            tripId = tripId,
            serviceDay = startDate ?: currentServiceDay,
            route = routeId?.let(timetable.routes::get),
            destination = stops.last().stopId?.takeIf { stops.size > 1 }?.let(timetable.stopNames::get),
            directionId = directionId,
            stopSequence = null,
            scheduled = null,
            predicted = time,
            isCancelled = false,
        )
    }

    /** An update placed on the stops of its trip, as if it were the trip of [serviceDay]. */
    private inner class TripProgress(
        private val update: TripUpdate,
        private val stopTimes: List<GtfsStopTime>,
        private val serviceDay: LocalDate,
    ) {
        /** The updates of the stops, by their position in [stopTimes]. */
        private val stops: Map<Int, StopUpdate> = buildMap {
            // A circular trip has the same stop twice, so each one is looked for after the last one.
            var next = 0
            update.stops.forEach { stop ->
                val position = (next..stopTimes.lastIndex).firstOrNull { stop.isAt(stopTimes[it]) }
                if (position != null) {
                    put(position, stop)
                    next = position + 1
                }
            }
        }

        fun isSameDay(): Boolean {
            if (update.startDate != null) return update.startDate == serviceDay
            val difference = stops.firstNotNullOfOrNull { (position, stop) ->
                stop.departure?.differenceFrom(stopTimes[position].departure)
                    ?: stop.arrival?.differenceFrom(stopTimes[position].arrival)
            }
            return if (difference != null) {
                difference.absoluteValue < maxDifference
            } else {
                serviceDay == currentServiceDay
            }
        }

        fun isCancelledAt(position: Int) =
            update.status == TripStatus.CANCELLED || stops[position]?.status == StopStatus.SKIPPED

        fun delayAt(position: Int): Duration? {
            // A stop that is skipped says nothing about the delay.
            val lastPosition = stops.filterValues { it.status != StopStatus.SKIPPED }.keys
                .filter { it <= position }
                .maxOrNull()
                ?: return update.delay
            val stop = stops.getValue(lastPosition)
            val stopTime = stopTimes[lastPosition]
            // Without data in the feed, both times are null.
            return stop.departure?.delayFrom(stopTime.departure)
                // A vehicle that arrives early waits for its time.
                ?: stop.arrival?.delayFrom(stopTime.arrival)?.coerceAtLeast(Duration.ZERO)
        }

        private fun TimeUpdate.delayFrom(scheduled: GtfsTime?) = differenceFrom(scheduled) ?: delay

        private fun TimeUpdate.differenceFrom(scheduled: GtfsTime?): Duration? =
            if (time != null && scheduled != null) time - scheduled.on(serviceDay, zone) else null

        private fun StopUpdate.isAt(stopTime: GtfsStopTime) =
            if (sequence != null) sequence == stopTime.sequence else stopId == stopTime.stopId
    }
}
