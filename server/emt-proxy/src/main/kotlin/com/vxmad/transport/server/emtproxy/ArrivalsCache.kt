package com.vxmad.transport.server.emtproxy

import com.vxmad.transport.core.network.emt.EmtArrivals
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val timeToLive = 15.seconds

/** A failure is kept too, so that a problem of EMT does not get more calls than usual. */
private val failureTimeToLive = 5.seconds

/** More than twice the stops of EMT. */
private const val MAX_STOPS = 10_000

/** Keeps the arrivals of each stop for some seconds. Simultaneous requests for a stop share one call. */
internal class ArrivalsCache(private val clock: Clock, private val load: (stopId: String) -> EmtArrivals) {
    private val entries = ConcurrentHashMap<String, Entry>()

    fun get(stopId: String): EmtArrivals {
        if (entries.size >= MAX_STOPS) entries.values.removeIf { it.expiresAt <= clock.now() }
        return entries.computeIfAbsent(stopId) { Entry(stopId) }.get()
    }

    private inner class Entry(private val stopId: String) {
        @Volatile
        var expiresAt = Instant.DISTANT_PAST
            private set
        private var arrivals: EmtArrivals? = null
        private var error: IOException? = null

        @Synchronized
        fun get(): EmtArrivals {
            if (clock.now() >= expiresAt) reload()
            return arrivals ?: throw checkNotNull(error)
        }

        private fun reload() {
            arrivals = null
            error = null
            try {
                arrivals = load(stopId)
                expiresAt = clock.now() + timeToLive
            } catch (e: IOException) {
                error = e
                expiresAt = clock.now() + failureTimeToLive
            }
        }
    }
}
