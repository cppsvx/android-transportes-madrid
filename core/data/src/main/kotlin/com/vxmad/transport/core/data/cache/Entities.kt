package com.vxmad.transport.core.data.cache

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vxmad.transport.core.common.TransportMode

// The tables of a feed belong to a snapshot: the result of one import. The number of the snapshot
// is part of every key (see SnapshotKeys), so the rows of an old and a new one do not mix.
// Days are counted from 1970-01-01, and times are in seconds.

/** Gives each import its number. */
@Entity(tableName = "snapshots")
data class SnapshotEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val mode: TransportMode)

/** The state of a feed, and which of its snapshots is the current one. */
@Entity(tableName = "feeds")
data class FeedEntity(
    @PrimaryKey val mode: TransportMode,
    /** 0 if nothing was imported yet. */
    val snapshotId: Long = 0,
    /** When [snapshotId] was last known to be the latest version, in milliseconds. */
    val updatedAt: Long? = null,
    /** The last day of the timetable. */
    val lastDay: Long? = null,
    val etag: String? = null,
    val lastModified: String? = null,
    val hasLastUpdateFailed: Boolean = false,
)

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey val key: Long,
    val routeId: String,
    val shortName: String?,
    val longName: String?,
    val colour: Int?,
    val textColour: Int?,
)

@Entity(tableName = "stops", indices = [Index("stopId")])
data class StopEntity(
    @PrimaryKey val key: Long,
    val stopId: String,
    val code: String?,
    val name: String,
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    val parentKey: Long?,
    val isWheelchairAccessible: Boolean?,
)

/** A group of days. */
@Entity(tableName = "services")
data class ServiceEntity(
    @PrimaryKey val key: Long,
    /** One bit per day of the week: Monday is 1, Tuesday is 2, Wednesday is 4… */
    val daysOfWeek: Int,
    val firstDay: Long,
    val lastDay: Long,
)

/** A day when a service runs or not, whatever [ServiceEntity] says. */
@Entity(tableName = "service_exceptions", primaryKeys = ["serviceKey", "day"])
data class ServiceExceptionEntity(val serviceKey: Long, val day: Long, val isAdded: Boolean)

/**
 * A stop of a pattern: a sequence of stops with the time to reach each one, which many trips share.
 * The times are relative to the start of the trip, and null if the feed does not give them.
 */
@Entity(tableName = "pattern_stops", indices = [Index("stopKey")])
data class PatternStopEntity(
    @PrimaryKey val key: Long,
    val patternKey: Long,
    val sequence: Int,
    val stopKey: Long,
    val arrivalOffset: Int?,
    val departureOffset: Int?,
    /** False at the last stop, and where the vehicle only lets people off. */
    val isBoardable: Boolean,
)

/** One run of a pattern on the days of a service. */
@Entity(tableName = "trips", indices = [Index("patternKey", "startTime")])
data class TripEntity(
    @PrimaryKey val key: Long,
    val tripId: String,
    val routeKey: Long,
    val serviceKey: Long,
    val patternKey: Long,
    val lastStopKey: Long,
    val shapeKey: Long?,
    val headsign: String?,
    val directionId: Int?,
    /** From the start of the service day. */
    val startTime: Int,
)

@Entity(tableName = "shapes")
data class ShapeEntity(
    @PrimaryKey val key: Long,
    /** In Google's encoded polyline format. */
    val points: String,
)
