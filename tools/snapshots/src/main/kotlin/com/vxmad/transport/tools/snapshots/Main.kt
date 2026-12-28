package com.vxmad.transport.tools.snapshots

import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.UnusableFeedException
import com.vxmad.transport.core.network.HttpFileDownloader
import java.io.File
import java.io.IOException
import kotlin.system.exitProcess
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Makes the snapshot of every feed with a timetable, in the folder given as an argument. It fails if a feed has a
 * problem, but the snapshots of the others are made in any case.
 */
fun main(args: Array<String>) {
    val directory = File(args.single())
    // The files of another run must not be published again.
    directory.deleteRecursively()
    val builder = SnapshotBuilder(HttpFileDownloader(), Clock.System, directory)
    val failed = buildAll(builder) { Thread.sleep(it.inWholeMilliseconds) }
    if (failed.isNotEmpty()) {
        System.err.println("Feeds without a snapshot: ${failed.joinToString()}")
        exitProcess(1)
    }
}

private val timetableFeeds = TransitFeed.entries.filter { it.hasTimetable }

/** The waits before trying a feed again, because the servers of the operators sometimes fail for a moment. */
private val retryPauses = listOf(30.seconds, 2.minutes)

/** Returns the feeds that failed. [pause] waits before another attempt. */
internal fun buildAll(builder: SnapshotBuilder, pause: (Duration) -> Unit): List<TransitFeed> =
    timetableFeeds.filterNot { builder.tryToBuild(it, retryPauses, pause) }

/** Returns false if it failed after all the [pauses], or if the feed itself is bad, which a retry does not fix. */
private fun SnapshotBuilder.tryToBuild(
    feed: TransitFeed,
    pauses: List<Duration>,
    pause: (Duration) -> Unit,
): Boolean = try {
    val manifest = build(feed)
    println("$feed: ${manifest.file}, from ${manifest.firstDay} to ${manifest.lastDay}")
    true
} catch (e: IOException) {
    System.err.println("$feed: $e")
    if (e is UnusableFeedException || pauses.isEmpty()) {
        false
    } else {
        pause(pauses.first())
        tryToBuild(feed, pauses.drop(1), pause)
    }
}
