package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.Cached
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.cache.FeedDao
import com.vxmad.transport.core.data.cache.FeedEntity
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.madridTimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Instant

/** How many updates in a row can be missed, for example without Wi-Fi, before the data is stale. */
private const val MISSED_UPDATES = 3

/** Says how old the saved data of each mode is. */
class FeedStatusRepository(private val dao: FeedDao, private val clock: Clock) {
    fun status(mode: TransportMode): Flow<FeedStatus> =
        dao.observe(mode).map { (it ?: FeedEntity(mode)).toStatus() }.distinctUntilChanged()

    /** Adds its status to data of [mode]. */
    internal fun <T> withStatus(mode: TransportMode, data: Flow<T>): Flow<Cached<T>> =
        combine(data.distinctUntilChanged(), status(mode), ::Cached)

    private fun FeedEntity.toStatus(): FeedStatus {
        val updated = updatedAt?.let(Instant::fromEpochMilliseconds)
        return FeedStatus(
            mode = mode,
            updatedAt = updated,
            hasLastUpdateFailed = hasLastUpdateFailed,
            isStale = hasLastUpdateFailed || (updated != null && (isOld(updated) || hasEnded())),
            hasTimetable = feed.hasTimetable,
        )
    }

    private val FeedEntity.feed get() = TransitFeed.entries.first { it.mode == mode }

    private fun FeedEntity.isOld(updated: Instant) = clock.now() - updated > feed.refreshInterval * MISSED_UPDATES

    private fun FeedEntity.hasEnded() = lastDay != null && clock.todayIn(madridTimeZone).toEpochDays() > lastDay
}
