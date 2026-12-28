package com.vxmad.transport.core.data.cache

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.areaCode
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.ServiceEntity
import com.vxmad.transport.core.feeds.ServiceExceptionEntity
import com.vxmad.transport.core.feeds.SnapshotKeys
import com.vxmad.transport.core.feeds.StopEntity
import kotlinx.coroutines.flow.Flow

/** SQLite accepts at most 999 parameters. */
private const val MAX_KEYS = 900

/**
 * Reads whole lines from the current snapshot of a feed.
 *
 * The tables have no index by route, because the import would be slower for everybody. Each query
 * reads the part of the table that belongs to the snapshot, once.
 */
@Dao
interface LineDao {
    /** Null if nothing was imported yet. It changes after each import. */
    @Query("SELECT snapshotId FROM feeds WHERE mode = :mode")
    fun observeSnapshotId(mode: TransportMode): Flow<Long?>

    /**
     * The line that a route belongs to, with the other routes that have its short name in the same area.
     * Null if the route is not in the timetable.
     */
    @Transaction
    suspend fun findLine(mode: TransportMode, routeId: String): LineRows? {
        val feed = findFeed(mode) ?: return null
        val keys = SnapshotKeys(feed.snapshotId).all
        val area = RouteRef(mode, routeId).areaCode
        val routes = findRoutesNamedLike(routeId, keys.first, keys.last)
            .filter { RouteRef(mode, it.routeId).areaCode == area }
        return if (routes.isEmpty()) null else readLine(feed, keys, routes)
    }

    /** Only for [findLine], which has the transaction. */
    suspend fun readLine(feed: FeedEntity, keys: LongRange, routes: List<RouteEntity>): LineRows {
        val routeKeys = routes.map { it.key }
        val trips = findTrips(routeKeys, keys.first, keys.last)
        val calls = findCalls(routeKeys, keys.first, keys.last)
        val serviceKeys = trips.map { it.serviceKey }.distinct().chunked(MAX_KEYS)
        return LineRows(
            lastDay = feed.lastDay,
            routes = routes,
            trips = trips,
            calls = calls,
            stops = calls.map { it.stopKey }.distinct().chunked(MAX_KEYS).flatMap { findStops(it) },
            services = serviceKeys.flatMap { findServices(it) },
            exceptions = serviceKeys.flatMap { findExceptions(it) },
        )
    }

    @Query("SELECT * FROM feeds WHERE mode = :mode")
    suspend fun findFeed(mode: TransportMode): FeedEntity?

    /** The route, and those with its short name in any area. */
    @Query(
        """
        SELECT * FROM routes
        WHERE `key` BETWEEN :firstKey AND :lastKey AND (
            routeId = :routeId OR shortName = (
                SELECT shortName FROM routes WHERE `key` BETWEEN :firstKey AND :lastKey AND routeId = :routeId
            )
        )
        ORDER BY `key`
        """,
    )
    suspend fun findRoutesNamedLike(routeId: String, firstKey: Long, lastKey: Long): List<RouteEntity>

    @Query(
        """
        SELECT serviceKey, patternKey, shapeKey, directionId, startTime FROM trips
        WHERE `key` BETWEEN :firstKey AND :lastKey AND routeKey IN (:routeKeys)
        """,
    )
    suspend fun findTrips(routeKeys: List<Long>, firstKey: Long, lastKey: Long): List<LineTripRow>

    @Query(
        """
        SELECT patternKey, stopKey, departureOffset, isBoardable FROM pattern_stops
        WHERE `key` BETWEEN :firstKey AND :lastKey AND patternKey IN (
            SELECT patternKey FROM trips
            WHERE `key` BETWEEN :firstKey AND :lastKey AND routeKey IN (:routeKeys)
        )
        ORDER BY patternKey, sequence
        """,
    )
    suspend fun findCalls(routeKeys: List<Long>, firstKey: Long, lastKey: Long): List<LineCallRow>

    @Query("SELECT * FROM stops WHERE `key` IN (:keys)")
    suspend fun findStops(keys: List<Long>): List<StopEntity>

    @Query("SELECT * FROM services WHERE `key` IN (:keys)")
    suspend fun findServices(keys: List<Long>): List<ServiceEntity>

    @Query("SELECT * FROM service_exceptions WHERE serviceKey IN (:serviceKeys)")
    suspend fun findExceptions(serviceKeys: List<Long>): List<ServiceExceptionEntity>

    /** An encoded polyline. Null if a new snapshot has taken the place of the one of [key]. */
    @Query("SELECT points FROM shapes WHERE `key` = :key")
    suspend fun findShape(key: Long): String?
}

/** What the tables have about a line. */
class LineRows(
    /** The last day of the timetable. */
    val lastDay: Long?,
    val routes: List<RouteEntity>,
    val trips: List<LineTripRow>,
    /** By pattern, and then in order. */
    val calls: List<LineCallRow>,
    val stops: List<StopEntity>,
    val services: List<ServiceEntity>,
    val exceptions: List<ServiceExceptionEntity>,
)

data class LineTripRow(
    val serviceKey: Long,
    val patternKey: Long,
    val shapeKey: Long?,
    val directionId: Int?,
    val startTime: Int,
)

data class LineCallRow(val patternKey: Long, val stopKey: Long, val departureOffset: Int?, val isBoardable: Boolean)
