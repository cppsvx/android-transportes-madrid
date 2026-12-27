package com.vxmad.transport.core.data.cache

import androidx.room.Dao
import androidx.room.Query
import com.vxmad.transport.core.feeds.PatternStopEntity
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.ServiceEntity
import com.vxmad.transport.core.feeds.ServiceExceptionEntity
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.TripEntity

/**
 * Reads whole timetables for the journey planner.
 *
 * The largest tables are read in pages. Without them, Android starts the query again for each 2 MB
 * and skips what it has already read, which takes several times longer.
 */
@Dao
interface PlannerDao {
    /** Those with some data. */
    @Query("SELECT * FROM feeds WHERE snapshotId > 0 ORDER BY snapshotId")
    suspend fun findFeeds(): List<FeedEntity>

    @Query("SELECT * FROM stops WHERE `key` BETWEEN :firstKey AND :lastKey")
    suspend fun findStops(firstKey: Long, lastKey: Long): List<StopEntity>

    @Query("SELECT * FROM services WHERE `key` BETWEEN :firstKey AND :lastKey")
    suspend fun findServices(firstKey: Long, lastKey: Long): List<ServiceEntity>

    @Query("SELECT * FROM service_exceptions WHERE serviceKey BETWEEN :firstKey AND :lastKey")
    suspend fun findExceptions(firstKey: Long, lastKey: Long): List<ServiceExceptionEntity>

    /** The import writes each pattern together and in order, so that is how they are here. */
    @Query("SELECT * FROM pattern_stops WHERE `key` BETWEEN :firstKey AND :lastKey ORDER BY `key` LIMIT :limit")
    suspend fun findCalls(firstKey: Long, lastKey: Long, limit: Int): List<PatternStopEntity>

    @Query(
        """
        SELECT `key`, patternKey, serviceKey, startTime FROM trips
        WHERE `key` BETWEEN :firstKey AND :lastKey ORDER BY `key` LIMIT :limit
        """,
    )
    suspend fun findTrips(firstKey: Long, lastKey: Long, limit: Int): List<PlannerTripRow>

    // For the few rows of some journeys. SQLite accepts at most 999 keys.

    @Query("SELECT * FROM trips WHERE `key` IN (:keys)")
    suspend fun findTripsWith(keys: Collection<Long>): List<TripEntity>

    @Query("SELECT * FROM routes WHERE `key` IN (:keys)")
    suspend fun findRoutesWith(keys: Collection<Long>): List<RouteEntity>

    @Query("SELECT * FROM stops WHERE `key` IN (:keys)")
    suspend fun findStopsWith(keys: Collection<Long>): List<StopEntity>
}

data class PlannerTripRow(val key: Long, val patternKey: Long, val serviceKey: Long, val startTime: Int)
