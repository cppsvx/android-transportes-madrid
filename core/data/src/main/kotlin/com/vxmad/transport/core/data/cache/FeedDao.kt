package com.vxmad.transport.core.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.vxmad.transport.core.common.TransportMode
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedDao {
    @Query("SELECT * FROM feeds WHERE mode = :mode")
    fun observe(mode: TransportMode): Flow<FeedEntity?>

    @Query("SELECT * FROM feeds WHERE mode = :mode")
    suspend fun find(mode: TransportMode): FeedEntity?

    @Upsert
    suspend fun save(feed: FeedEntity)

    /** The server says that there is no newer version. */
    @Query("UPDATE feeds SET updatedAt = :now, hasLastUpdateFailed = 0 WHERE mode = :mode")
    suspend fun markCurrent(mode: TransportMode, now: Long)

    @Transaction
    suspend fun markFailed(mode: TransportMode) {
        insertIfMissing(FeedEntity(mode))
        setFailed(mode)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(feed: FeedEntity)

    @Query("UPDATE feeds SET hasLastUpdateFailed = 1 WHERE mode = :mode")
    suspend fun setFailed(mode: TransportMode)
}
