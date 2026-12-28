package com.vxmad.transport.core.data.cache

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.feeds.KEYS_PER_SNAPSHOT
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.ServiceEntity
import com.vxmad.transport.core.feeds.StopEntity
import kotlinx.coroutines.flow.Flow

/** Reads the current snapshot of each feed: the rows whose keys are in the range of `feeds.snapshotId`. */
@Dao
interface TimetableDao {
    @Query(
        """
        SELECT stops.* FROM feeds
        JOIN stops ON stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
            AND stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        WHERE feeds.mode = :mode
        ORDER BY stops.name, stops.stopId
        """,
    )
    fun observeStops(mode: TransportMode): Flow<List<StopEntity>>

    @Query(
        """
        SELECT stops.* FROM feeds
        JOIN stops ON stops.stopId = :stopId
            AND stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
            AND stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        WHERE feeds.mode = :mode
        """,
    )
    fun observeStop(mode: TransportMode, stopId: String): Flow<StopEntity?>

    /** The modes with some stop that is accessible in a wheelchair. */
    @Query(
        """
        SELECT feeds.mode FROM feeds WHERE EXISTS (
            SELECT 1 FROM stops WHERE stops.isWheelchairAccessible
                AND stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
                AND stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        )
        """,
    )
    fun observeAccessibleModes(): Flow<List<TransportMode>>

    /** The modes that have stops, but none in this area. */
    @Query(
        """
        SELECT feeds.mode FROM feeds WHERE EXISTS (
            SELECT 1 FROM stops WHERE stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
                AND stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        ) AND NOT EXISTS (
            SELECT 1 FROM stops WHERE stops.latitude BETWEEN :south AND :north
                AND stops.longitude BETWEEN :west AND :east
                AND stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
                AND stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        )
        """,
    )
    fun observeModesOutOf(south: Double, west: Double, north: Double, east: Double): Flow<List<TransportMode>>

    @Query(
        """
        SELECT routes.* FROM feeds
        JOIN routes ON routes.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
            AND routes.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        WHERE feeds.mode = :mode
        ORDER BY routes.key
        """,
    )
    fun observeRoutes(mode: TransportMode): Flow<List<RouteEntity>>

    /** The routes with some trip that people can board at a stop, on any day. */
    @Query(
        """
        SELECT * FROM routes WHERE routes.key IN (
            SELECT trips.routeKey FROM feeds
            JOIN stops ON stops.stopId = :stopId
                AND stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
                AND stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
            JOIN pattern_stops ON pattern_stops.stopKey = stops.key AND pattern_stops.isBoardable
            JOIN trips ON trips.patternKey = pattern_stops.patternKey
            WHERE feeds.mode = :mode
        )
        ORDER BY routes.key
        """,
    )
    fun observeRoutesAt(mode: TransportMode, stopId: String): Flow<List<RouteEntity>>

    /**
     * Every stop of every route, also those where nobody can board. The trips are many more than their
     * patterns, so the repeated ones are left out before looking for the stops.
     */
    @Query(
        """
        SELECT DISTINCT routes.routeId, stops.stopId FROM (
            SELECT DISTINCT trips.routeKey, trips.patternKey FROM feeds
            JOIN trips ON trips.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
                AND trips.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
            WHERE feeds.mode = :mode
        ) AS used
        JOIN pattern_stops ON pattern_stops.patternKey = used.patternKey
        JOIN stops ON stops.key = pattern_stops.stopKey
        JOIN routes ON routes.key = used.routeKey
        """,
    )
    fun observeRouteStops(mode: TransportMode): Flow<List<RouteStopRow>>

    /** The hours of the clock, from 0 to 23, when some trip of each route starts, on any day. */
    @Query(
        """
        SELECT DISTINCT routeKey, startTime / 3600 % 24 AS hour FROM trips
        WHERE `key` BETWEEN :firstKey AND :lastKey
        """,
    )
    suspend fun findStartHours(firstKey: Long, lastKey: Long): List<StartHourRow>

    /**
     * The departures from a stop of the trips that belong to [day], between two times of that day.
     *
     * [dayOfWeek] is the bit of the day in [ServiceEntity.daysOfWeek]. An exception for that day
     * decides; without one, the week does.
     */
    @Query(
        """
        SELECT trips.tripId, trips.directionId, pattern_stops.sequence,
            trips.startTime + pattern_stops.departureOffset AS time,
            COALESCE(trips.headsign, last_stops.name) AS destination,
            routes.*
        FROM feeds
        JOIN stops ON stops.stopId = :stopId
            AND stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
            AND stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        JOIN pattern_stops ON pattern_stops.stopKey = stops.key AND pattern_stops.isBoardable
        JOIN trips ON trips.patternKey = pattern_stops.patternKey
            AND trips.startTime >= :from - pattern_stops.departureOffset
            AND trips.startTime < :until - pattern_stops.departureOffset
        JOIN services ON services.key = trips.serviceKey
        JOIN routes ON routes.key = trips.routeKey
        LEFT JOIN stops AS last_stops ON last_stops.key = trips.lastStopKey
        WHERE feeds.mode = :mode AND COALESCE(
            (SELECT isAdded FROM service_exceptions WHERE serviceKey = services.key AND day = :day),
            (services.daysOfWeek & :dayOfWeek) != 0 AND :day BETWEEN services.firstDay AND services.lastDay
        )
        ORDER BY time, trips.key
        """,
    )
    fun observeDepartures(
        mode: TransportMode,
        stopId: String,
        day: Long,
        dayOfWeek: Int,
        from: Long,
        until: Long,
    ): Flow<List<DepartureRow>>

    /**
     * Every stop of some trips, in order. It reads all the trips of the mode, so it is only for
     * small feeds, and SQLite accepts at most 999 [tripIds].
     */
    @Query(
        """
        SELECT trips.tripId, stops.stopId, pattern_stops.sequence,
            trips.startTime + pattern_stops.arrivalOffset AS arrival,
            trips.startTime + pattern_stops.departureOffset AS departure
        FROM feeds
        JOIN trips ON trips.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
            AND trips.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        JOIN pattern_stops ON pattern_stops.patternKey = trips.patternKey
            AND pattern_stops.key >= feeds.snapshotId * $KEYS_PER_SNAPSHOT
            AND pattern_stops.key < (feeds.snapshotId + 1) * $KEYS_PER_SNAPSHOT
        JOIN stops ON stops.key = pattern_stops.stopKey
        WHERE feeds.mode = :mode AND trips.tripId IN (:tripIds)
        ORDER BY trips.key, pattern_stops.sequence
        """,
    )
    suspend fun findTripStops(mode: TransportMode, tripIds: Collection<String>): List<TripStopRow>
}

data class StartHourRow(val routeKey: Long, val hour: Int)

data class RouteStopRow(val routeId: String, val stopId: String)

/** The times are in seconds from the start of the service day. */
data class TripStopRow(
    val tripId: String,
    val stopId: String,
    val sequence: Int,
    val arrival: Int?,
    val departure: Int?,
)

data class DepartureRow(
    val tripId: String,
    val directionId: Int?,
    val sequence: Int,
    /** In seconds from the start of the service day. */
    val time: Int,
    val destination: String?,
    @Embedded val route: RouteEntity,
)
