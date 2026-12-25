package com.vxmad.transport.core.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.vxmad.transport.core.common.TransportMode

/** Writes snapshots. The inserts block, because the parser that feeds them does too. */
@Dao
interface SnapshotDao {
    @Insert
    suspend fun create(snapshot: SnapshotEntity): Long

    @Query("SELECT id FROM snapshots WHERE mode = :mode AND id != :currentId")
    suspend fun findOthers(mode: TransportMode, currentId: Long): List<Long>

    @Query("DELETE FROM snapshots WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    fun insertRoutes(routes: List<RouteEntity>)

    @Insert
    fun insertStops(stops: List<StopEntity>)

    @Insert
    fun insertServices(services: List<ServiceEntity>)

    @Insert
    fun insertServiceExceptions(exceptions: List<ServiceExceptionEntity>)

    @Insert
    fun insertPatternStops(stops: List<PatternStopEntity>)

    @Insert
    fun insertTrips(trips: List<TripEntity>)

    @Insert
    fun insertShapes(shapes: List<ShapeEntity>)
}
