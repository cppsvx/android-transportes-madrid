package com.vxmad.transport.core.data

import com.vxmad.transport.core.network.fares.faresOfTheApp
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Instant

class FareRepositoryTest {
    @Test
    fun `the day changes at midnight in Madrid, and the fares are read only once`() = runTest {
        var now = Instant.parse("2026-12-31T22:59:00Z")
        val clock = object : Clock {
            override fun now() = now
        }
        var readCount = 0
        val repository = FareRepository(
            read = {
                readCount++
                faresOfTheApp()
            },
            clock = clock,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        assertEquals(LocalDate(2026, 12, 31), repository.today().day)
        now = Instant.parse("2026-12-31T23:00:00Z")
        assertEquals(LocalDate(2027, 1, 1), repository.today().day)
        assertEquals(1, readCount)
    }
}
