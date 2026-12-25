package com.vxmad.transport.core.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.feeds.PatternStopEntity
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.ServiceEntity
import com.vxmad.transport.core.feeds.ServiceExceptionEntity
import com.vxmad.transport.core.feeds.ShapeEntity
import com.vxmad.transport.core.feeds.SnapshotRows
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.TripEntity

/** Writes snapshots. The inserts block, because the parser that feeds them does too. */
@Dao
interface SnapshotDao : SnapshotRows {
    @Insert
    suspend fun create(snapshot: SnapshotEntity): Long

    @Query("SELECT id FROM snapshots WHERE mode = :mode AND id != :currentId")
    suspend fun findOthers(mode: TransportMode, currentId: Long): List<Long>

    @Query("DELETE FROM snapshots WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    override fun insertRoutes(routes: List<RouteEntity>)

    @Insert
    override fun insertStops(stops: List<StopEntity>)

    @Insert
    override fun insertServices(services: List<ServiceEntity>)

    @Insert
    override fun insertServiceExceptions(exceptions: List<ServiceExceptionEntity>)

    @Insert
    override fun insertPatternStops(stops: List<PatternStopEntity>)

    @Insert
    override fun insertTrips(trips: List<TripEntity>)

    @Insert
    override fun insertShapes(shapes: List<ShapeEntity>)
}
