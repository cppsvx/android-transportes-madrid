package com.vxmad.transport.core.network.gtfsrt

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.decode
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Reads the GTFS-RT feeds in JSON, which need no library for protocol buffers. */
class GtfsRtClient(private val fetcher: TextFetcher) {
    /** It blocks. */
    @Throws(IOException::class)
    fun tripUpdates(url: String): RealTimeFeed = fetcher.decode(url, FeedJson.serializer()).toFeed()

    /** The alerts of the feed, which are those of [mode]. It blocks. */
    @Throws(IOException::class)
    fun alerts(url: String, mode: TransportMode): AlertFeed =
        fetcher.decode(url, FeedJson.serializer()).toAlertFeed(mode)
}

// The names are those of the JSON form of GTFS-RT. It writes 64-bit numbers as text, which the
// decoder accepts. The states are text here so that a new one does not break the whole feed.

@Serializable
private class FeedJson(val header: HeaderJson, val entity: List<EntityJson> = emptyList())

@Serializable
private class HeaderJson(val timestamp: Long)

@Serializable
private class EntityJson(
    val id: String,
    val isDeleted: Boolean = false,
    val tripUpdate: TripUpdateJson? = null,
    val alert: AlertJson? = null,
)

@Serializable
private class TripUpdateJson(
    val trip: TripJson,
    val stopTimeUpdate: List<StopTimeUpdateJson> = emptyList(),
    val delay: Int? = null,
)

@Serializable
private class TripJson(
    val tripId: String? = null,
    val routeId: String? = null,
    val directionId: Int? = null,
    val startDate: String? = null,
    val scheduleRelationship: String? = null,
)

@Serializable
private class StopTimeUpdateJson(
    val stopSequence: Int? = null,
    val stopId: String? = null,
    val arrival: TimeJson? = null,
    val departure: TimeJson? = null,
    val scheduleRelationship: String? = null,
)

@Serializable
private class TimeJson(val time: Long? = null, val delay: Int? = null)

private fun FeedJson.toFeed() = RealTimeFeed(
    timestamp = Instant.fromEpochSeconds(header.timestamp),
    trips = entity.filterNot { it.isDeleted }.mapNotNull { it.tripUpdate?.toTripUpdate(entityId = it.id) },
)

private fun FeedJson.toAlertFeed(mode: TransportMode) = AlertFeed(
    timestamp = Instant.fromEpochSeconds(header.timestamp),
    alerts = entity.filterNot { it.isDeleted }.mapNotNull { it.alert?.toAlert(mode, it.id) },
)

private fun TripUpdateJson.toTripUpdate(entityId: String) = TripUpdate(
    tripId = trip.tripId ?: entityId,
    routeId = trip.routeId,
    directionId = trip.directionId,
    startDate = trip.startDate?.let { LocalDate.Formats.ISO_BASIC.parseOrNull(it) },
    status = when (trip.scheduleRelationship) {
        "CANCELED", "DELETED" -> TripStatus.CANCELLED
        "ADDED", "NEW", "UNSCHEDULED" -> TripStatus.ADDED
        else -> TripStatus.SCHEDULED
    },
    delay = delay?.seconds,
    stops = stopTimeUpdate.map { it.toStopUpdate() },
)

private fun StopTimeUpdateJson.toStopUpdate() = StopUpdate(
    stopId = stopId,
    sequence = stopSequence,
    arrival = arrival?.toTimeUpdate(),
    departure = departure?.toTimeUpdate(),
    status = when (scheduleRelationship) {
        "SKIPPED" -> StopStatus.SKIPPED
        "NO_DATA" -> StopStatus.NO_DATA
        else -> StopStatus.SCHEDULED
    },
)

private fun TimeJson.toTimeUpdate() = TimeUpdate(
    // Some producers write 0 when they only know the delay.
    time = time?.takeIf { it > 0 }?.let(Instant::fromEpochSeconds),
    delay = delay?.seconds,
)
