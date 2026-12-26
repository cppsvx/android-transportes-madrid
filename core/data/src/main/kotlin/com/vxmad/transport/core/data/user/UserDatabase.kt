package com.vxmad.transport.core.data.user

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.FavouriteType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favourites", primaryKeys = ["type", "source", "itemId"])
data class FavouriteEntity(
    val type: FavouriteType,
    val source: String,
    val itemId: String,
    /** The favourites are shown from the lowest to the highest. There can be gaps. */
    val position: Int,
)

internal fun FavouriteEntity.toFavourite() = Favourite(type, source, itemId)

@Dao
interface FavouriteDao {
    @Query("SELECT * FROM favourites ORDER BY position")
    fun observeAll(): Flow<List<FavouriteEntity>>

    /** Removes the favourite, or adds it at the end if it was not there. */
    @Transaction
    suspend fun toggle(type: FavouriteType, source: String, itemId: String) {
        if (delete(type, source, itemId) == 0) {
            insert(FavouriteEntity(type, source, itemId, position = (lastPosition() ?: 0) + 1))
        }
    }

    /**
     * Puts [order] in that order, in the places that they have now between them. The favourites that
     * are not in it stay where they are, and what is no longer a favourite is ignored.
     */
    @Transaction
    suspend fun reorder(order: List<Favourite>) {
        val saved = findAll().associateBy { it.toFavourite() }
        val moved = order.distinct().mapNotNull(saved::get)
        val positions = moved.map { it.position }.sorted()
        update(moved.zip(positions) { favourite, position -> favourite.copy(position = position) })
    }

    @Query("SELECT * FROM favourites")
    suspend fun findAll(): List<FavouriteEntity>

    @Update
    suspend fun update(favourites: List<FavouriteEntity>)

    @Insert
    suspend fun insert(favourite: FavouriteEntity)

    /** Returns how many rows it deleted. */
    @Query("DELETE FROM favourites WHERE type = :type AND source = :source AND itemId = :itemId")
    suspend fun delete(type: FavouriteType, source: String, itemId: String): Int

    @Query("SELECT MAX(position) FROM favourites")
    suspend fun lastPosition(): Int?
}

/**
 * What the user creates. It cannot be downloaded again, so it is not in the same file as the
 * timetables (docs/DECISIONS.md, D12), and a new version always needs a migration.
 */
@Database(entities = [FavouriteEntity::class], version = 1)
abstract class UserDatabase : RoomDatabase() {
    abstract fun favouriteDao(): FavouriteDao

    companion object {
        const val FILE_NAME = "user.db"

        fun open(context: Context): UserDatabase =
            Room.databaseBuilder(context, UserDatabase::class.java, FILE_NAME).build()
    }
}
