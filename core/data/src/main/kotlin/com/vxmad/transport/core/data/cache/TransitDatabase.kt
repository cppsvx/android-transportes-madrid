package com.vxmad.transport.core.data.cache

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.vxmad.transport.core.feeds.PatternStopEntity
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.ServiceEntity
import com.vxmad.transport.core.feeds.ServiceExceptionEntity
import com.vxmad.transport.core.feeds.ShapeEntity
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.TripEntity
import java.io.File

/**
 * The timetables of the operators. All of it can be downloaded again, so it is in a folder that
 * Android does not back up. What the user creates, such as favourites, must go in another file
 * (docs/DECISIONS.md, D12).
 */
@Database(
    entities = [
        SnapshotEntity::class,
        FeedEntity::class,
        RouteEntity::class,
        StopEntity::class,
        ServiceEntity::class,
        ServiceExceptionEntity::class,
        PatternStopEntity::class,
        TripEntity::class,
        ShapeEntity::class,
    ],
    version = 2,
    // 2: the version of the reader in the feeds.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class TransitDatabase : RoomDatabase() {
    abstract fun feedDao(): FeedDao

    abstract fun snapshotDao(): SnapshotDao

    abstract fun timetableDao(): TimetableDao

    abstract fun lineDao(): LineDao

    abstract fun plannerDao(): PlannerDao

    companion object {
        const val FILE_NAME = "transit.db"

        fun open(context: Context): TransitDatabase =
            Room.databaseBuilder(
                context,
                TransitDatabase::class.java,
                File(context.noBackupFilesDir, FILE_NAME).path,
            ).build()
    }
}
