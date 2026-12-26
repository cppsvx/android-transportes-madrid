package com.vxmad.transport.server.emtproxy

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val madrid = TimeZone.of("Europe/Madrid")
private val window = 1.minutes

/** The calls to EMT that are left today, so that many callers cannot use up those of the account. */
internal class DailyBudget(private val limit: Int, private val clock: Clock) {
    private var day: LocalDate? = null
    private var used = 0

    @Synchronized
    fun spend() {
        val today = clock.todayIn(madrid)
        if (day != today) {
            day = today
            used = 0
        }
        if (used >= limit) throw LimitReachedException("The $limit calls of the day have run out")
        used++
    }
}

/** Counts the requests of each caller. The addresses are only in memory, for a minute at most. */
internal class RateLimiter(private val limitPerMinute: Int, private val clock: Clock) {
    private var start = Instant.DISTANT_PAST
    private val counts = HashMap<String, Int>()

    /** False if the caller has made too many in this minute. */
    @Synchronized
    fun accept(caller: String): Boolean {
        val now = clock.now()
        if (now - start !in 0.minutes..<window) {
            start = now
            counts.clear()
        }
        return counts.merge(caller, 1, Int::plus)!! <= limitPerMinute
    }
}
