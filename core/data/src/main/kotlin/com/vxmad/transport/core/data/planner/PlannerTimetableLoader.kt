package com.vxmad.transport.core.data.planner

import androidx.room.withTransaction
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.planner.StopPattern
import com.vxmad.transport.core.common.planner.StopPatternBuilder
import com.vxmad.transport.core.common.planner.TransitNetwork
import com.vxmad.transport.core.common.planner.estimatedPattern
import com.vxmad.transport.core.data.cache.FeedEntity
import com.vxmad.transport.core.data.cache.PlannerDao
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.feeds.SnapshotKeys
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.TransitFeed
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.lang.ref.SoftReference

private const val PAGE_SIZE = 20_000

/** Reads the timetables from the phone, and keeps them for the next search while there is memory. */
internal class PlannerTimetableLoader(private val database: TransitDatabase) {
    private val dao = database.plannerDao()
    private val mutex = Mutex()
    private var last = SoftReference<PlannerTimetable>(null)

    /** The current timetables. Null if nothing was downloaded yet. */
    suspend fun load(): PlannerTimetable? = mutex.withLock {
        val feeds = dao.findFeeds()
        val saved = last.get()?.takeIf { it.snapshots == feeds.snapshots() }
        when {
            feeds.isEmpty() -> null

            saved != null -> saved

            // In a transaction, because an import deletes the old rows.
            else -> database.withTransaction { read(dao.findFeeds()) }.also { last = SoftReference(it) }
        }
    }

    private suspend fun read(feeds: List<FeedEntity>): PlannerTimetable {
        val reader = TimetableReader(dao)
        feeds.forEach { feed ->
            val hasTimetable = TransitFeed.entries.first { it.mode == feed.mode }.hasTimetable
            reader.read(SnapshotKeys(feed.snapshotId).all, hasTimetable)
        }
        return reader.toTimetable(feeds)
    }
}

internal fun List<FeedEntity>.snapshots() = associate { it.mode to it.snapshotId }

private class TimetableReader(private val dao: PlannerDao) {
    private val stopNumbers = HashMap<Long, Int>()
    private val places = mutableListOf<GeoPoint>()
    private val stopKeys = mutableListOf<Long>()
    private val accessibleStops = HashSet<Int>()
    private val patterns = mutableListOf<StopPattern>()
    private val firstCallKeys = mutableListOf<Long>()
    private val untimedPatterns = mutableListOf<StopPattern>()
    private val untimedTripKeys = mutableListOf<Long>()
    private val services = mutableListOf<ServiceCalendar>()
    private val tripKeys = mutableListOf<LongArray>()
    private val tripPatterns = IntList()
    private val tripServices = IntList()
    private val tripStarts = IntList()

    suspend fun read(keys: LongRange, hasTimetable: Boolean) {
        val stops = dao.findStops(keys.first, keys.last).associateBy { it.key }
        if (hasTimetable) readTrips(keys, readPatterns(keys, stops)) else readUntimed(keys, stops)
    }

    fun toTimetable(feeds: List<FeedEntity>) = PlannerTimetable(
        snapshots = feeds.snapshots(),
        network = TransitNetwork(places, patterns, untimedPatterns, accessibleStops),
        stopKeys = stopKeys.toLongArray(),
        firstCallKeys = firstCallKeys.toLongArray(),
        untimedTripKeys = untimedTripKeys.toLongArray(),
        trips = TripTable(
            keys = tripKeys.flatMapTo(ArrayList(tripKeys.sumOf { it.size })) { it.asIterable() }.toLongArray(),
            patterns = tripPatterns.toArray(),
            serviceOf = tripServices.toArray(),
            starts = tripStarts.toArray(),
            services = services,
        ),
    )

    /** Returns the position of each pattern in [patterns], by its key. Those with impossible times are left out. */
    private suspend fun readPatterns(keys: LongRange, stops: Map<Long, StopEntity>): Map<Long, Int> {
        val numbers = HashMap<Long, Int>()
        val builder = StopPatternBuilder()
        var current = 0L
        var firstKey = 0L
        fun finish() {
            if (builder.isEmpty) return
            val pattern = builder.build()
            if (!pattern.isPossible(places)) return
            numbers[current] = patterns.size
            patterns += pattern
            firstCallKeys += firstKey
        }
        forEachPage(keys, { it.key }, { first -> dao.findCalls(first, keys.last, PAGE_SIZE) }) { calls ->
            calls.forEach {
                if (it.patternKey != current) finish()
                if (builder.isEmpty) firstKey = it.key
                current = it.patternKey
                builder.add(numberOf(it.stopKey, stops), it.arrivalOffset, it.departureOffset, it.isBoardable)
            }
        }
        finish()
        return numbers
    }

    private suspend fun readTrips(keys: LongRange, patternNumbers: Map<Long, Int>) {
        val serviceNumbers = readServices(keys)
        forEachPage(keys, { it.key }, { first -> dao.findTrips(first, keys.last, PAGE_SIZE) }) { trips ->
            // The feeds have some trips of services that they do not describe, so these never run.
            val known = trips.filter { it.serviceKey in serviceNumbers && it.patternKey in patternNumbers }
            tripKeys += LongArray(known.size) { known[it].key }
            known.forEach {
                tripPatterns.add(patternNumbers.getValue(it.patternKey))
                tripServices.add(serviceNumbers.getValue(it.serviceKey))
                tripStarts.add(it.startTime)
            }
        }
    }

    private suspend fun readServices(keys: LongRange): Map<Long, Int> {
        val exceptions = dao.findExceptions(keys.first, keys.last).groupBy { it.serviceKey }
        return dao.findServices(keys.first, keys.last).associate { service ->
            services += ServiceCalendar(
                daysOfWeek = service.daysOfWeek,
                days = service.firstDay..service.lastDay,
                exceptions = exceptions[service.key].orEmpty().associate { it.day to it.isAdded },
            )
            service.key to services.lastIndex
        }
    }

    /** Each trip of a mode without a timetable is one way of a line. */
    private suspend fun readUntimed(keys: LongRange, stops: Map<Long, StopEntity>) {
        val calls = dao.findCalls(keys.first, keys.last, PAGE_SIZE).groupBy { it.patternKey }
        dao.findTrips(keys.first, keys.last, PAGE_SIZE).forEach { trip ->
            val numbers = calls.getValue(trip.patternKey).map { numberOf(it.stopKey, stops) }.toIntArray()
            untimedPatterns += estimatedPattern(numbers, places)
            untimedTripKeys += trip.key
        }
    }

    /** Only the stops where something stops have a number. */
    private fun numberOf(stopKey: Long, stops: Map<Long, StopEntity>): Int = stopNumbers.getOrPut(stopKey) {
        val stop = stops.getValue(stopKey)
        places += GeoPoint(stop.latitude, stop.longitude)
        stopKeys += stopKey
        // Null is that the operator does not say it, so it is not a yes.
        if (stop.isWheelchairAccessible == true) accessibleStops += places.lastIndex
        places.lastIndex
    }
}

private inline fun <T> forEachPage(
    keys: LongRange,
    keyOf: (T) -> Long,
    read: (firstKey: Long) -> List<T>,
    action: (List<T>) -> Unit,
) {
    var first = keys.first
    while (true) {
        val page = read(first)
        action(page)
        if (page.size < PAGE_SIZE) return
        first = keyOf(page.last()) + 1
    }
}
