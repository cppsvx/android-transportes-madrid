package com.vxmad.transport.core.data

import kotlin.time.Clock
import kotlin.time.Instant

/** A clock that stands still. It starts on Thursday 2026-12-24 at 12:00 in Madrid. */
class TestClock(var now: Instant = Instant.parse("2026-12-24T11:00:00Z")) : Clock {
    override fun now() = now
}
