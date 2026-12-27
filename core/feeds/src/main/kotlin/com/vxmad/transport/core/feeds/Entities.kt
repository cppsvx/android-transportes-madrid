package com.vxmad.transport.core.feeds

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// The tables of a feed. They belong to a snapshot: the result of one import. The number of the
// snapshot is part of every key (see SnapshotKeys), so the rows of an old and a new one do not mix.
// Days are counted from 1970-01-01, and times are in seconds.
//
// The snapshot files have the same tables: see SnapshotFormat.kt. After changing one, change it there
// too, with a migration (docs/DECISIONS.md, D18).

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
