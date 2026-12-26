package com.vxmad.transport.tools.snapshots

import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.network.HttpFileDownloader
import java.io.File
import java.io.IOException
import kotlin.system.exitProcess
import kotlin.time.Clock

/**
 * Makes the snapshot of every feed with a timetable, in the folder given as an argument. It fails if a feed has a
 * problem, but the snapshots of the others are made in any case.
 */
fun main(args: Array<String>) {
    val directory = File(args.single())
    // The files of another run must not be published again.
    directory.deleteRecursively()
    val failed = buildAll(SnapshotBuilder(HttpFileDownloader(), Clock.System, directory))
    if (failed.isNotEmpty()) {
        System.err.println("Feeds without a snapshot: ${failed.joinToString()}")
        exitProcess(1)
    }
}

private val timetableFeeds = TransitFeed.entries.filter { it.hasTimetable }

/** Returns the feeds that failed. */
internal fun buildAll(builder: SnapshotBuilder): List<TransitFeed> = timetableFeeds.filterNot { feed ->
    try {
        val manifest = builder.build(feed)
        println("$feed: ${manifest.file}, from ${manifest.firstDay} to ${manifest.lastDay}")
        true
    } catch (e: IOException) {
        System.err.println("$feed: $e")
        false
    }
}
