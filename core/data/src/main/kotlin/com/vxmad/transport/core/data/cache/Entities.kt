package com.vxmad.transport.core.data.cache

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.vxmad.transport.core.common.TransportMode

// Which data the app has. The tables with the data itself are in :core:feeds.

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
    /** The version of the file that was imported: for a published snapshot, its checksum. */
    val etag: String? = null,
    val lastModified: String? = null,
    val hasLastUpdateFailed: Boolean = false,
    /** The `TransitFeed.readerVersion` of the app that imported it. */
    @ColumnInfo(defaultValue = "1") val readerVersion: Int = 1,
)
