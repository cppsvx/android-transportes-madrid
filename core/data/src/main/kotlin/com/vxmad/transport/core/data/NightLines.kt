package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.lines.isNightLine
import com.vxmad.transport.core.data.cache.TimetableDao
import com.vxmad.transport.core.feeds.KEYS_PER_SNAPSHOT
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.SnapshotKeys
import com.vxmad.transport.core.feeds.TransitFeed
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Knows which routes run only at night. It reads the trips of the whole feed, so it remembers the
 * answer until there is a new timetable: share it.
 */
class NightLines(private val dao: TimetableDao) {
    private class Answer(val snapshotId: Long, val routeKeys: Set<Long>)

    private val mutex = Mutex()
    private val answers = HashMap<TransportMode, Answer>()

    /** The keys of the [routes] that run only at night. All of them are of the same timetable. */
    suspend fun among(mode: TransportMode, routes: List<RouteEntity>): Set<Long> {
        // The trips of a mode without a timetable have no real hours.
        val hasTimetable = TransitFeed.entries.any { it.mode == mode && it.hasTimetable }
        if (routes.isEmpty() || !hasTimetable) return emptySet()
        val snapshotId = routes.first().key / KEYS_PER_SNAPSHOT
        return mutex.withLock {
            val known = answers[mode]?.takeIf { it.snapshotId == snapshotId }
            (known ?: read(snapshotId).also { answers[mode] = it }).routeKeys
        }
    }

    suspend fun toRoutes(mode: TransportMode, routes: List<RouteEntity>): List<Route> {
        val nightKeys = among(mode, routes)
        return routes.map { it.toRoute(mode, isNight = it.key in nightKeys) }
    }

    private suspend fun read(snapshotId: Long): Answer {
        val keys = SnapshotKeys(snapshotId).all
        val hours = dao.findStartHours(keys.first, keys.last).groupBy({ it.routeKey }, { it.hour })
        return Answer(snapshotId, hours.filterValues(::isNightLine).keys)
    }
}
