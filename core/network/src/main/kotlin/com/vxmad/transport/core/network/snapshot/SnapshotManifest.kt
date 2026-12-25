package com.vxmad.transport.core.network.snapshot

import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

private val json = Json { prettyPrint = true }

/** What is published next to the snapshot of a mode, to find it, check it and credit its source. */
@Serializable
data class SnapshotManifest(
    /** The name of the snapshot: a SQLite file, compressed with gzip. Each version has another name. */
    val file: String,
    /** Of the compressed file, in lower-case hexadecimal. */
    val sha256: String,
    /** When the feed was last checked, even if it had not changed. */
    val publishedAt: Instant,
    val firstDay: LocalDate,
    val lastDay: LocalDate,
    val source: SnapshotSource,
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        fun nameFor(mode: TransportMode) = "${mode.name.lowercase()}.json"
    }
}

/** What the licences of the operators ask to say about the data (docs/DATA_SOURCES.md). */
@Serializable
data class SnapshotSource(
    val url: String,
    /** As its server gives it. Null if it does not. */
    val lastModified: String?,
    val attribution: String,
    val attributionUrl: String,
    val licence: String,
    val licenceUrl: String,
    /** How the snapshot differs from the data of the operator. */
    val changes: String,
)
