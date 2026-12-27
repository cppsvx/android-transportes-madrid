package com.vxmad.transport.core.data.planner

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.import
import com.vxmad.transport.core.data.inMemoryDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
class PlannerTimetableTest {
    private val database = inMemoryDatabase()
    private val loader = PlannerTimetableLoader(database)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `without data there is no timetable`() = runBlocking { assertNull(loader.load()) }

    @Test
    fun `it is read once for each import`() = runBlocking {
        database.import()
        val first = checkNotNull(loader.load())
        assertEquals(setOf(TransportMode.CERCANIAS), first.snapshots.keys)
        assertSame(first, loader.load())

        database.import()

        assertNotSame(first, loader.load())
    }

    @Test
    fun `it has the trips of a period on their days`() = runBlocking {
        database.import()

        // The 24th is a Thursday, and on the 25th only the trip of the holiday runs.
        assertEquals(
            listOf(LocalDate(2026, 12, 24) to 13 * 3600 + 600, LocalDate(2026, 12, 24) to 23 * 3600 + 3300),
            runs(from = "2026-12-24T12:00:00Z", hours = 12),
        )
        assertEquals(
            listOf(LocalDate(2026, 12, 25) to 12 * 3600 + 2400),
            runs(from = "2026-12-25T06:00:00Z", hours = 12),
        )
    }

    @Test
    fun `after midnight it has the trips that are still running`() = runBlocking {
        database.import()

        assertEquals(
            listOf(LocalDate(2026, 12, 24) to 23 * 3600 + 3300),
            runs(from = "2026-12-24T23:10:00Z", hours = 1),
        )
    }

    /** The day and the start of each trip, in seconds from the midnight of its day in Madrid. */
    private suspend fun runs(from: String, hours: Int): List<Pair<LocalDate, Int>> {
        val start = Instant.parse(from)
        val midnight = Instant.parse("2026-12-23T23:00:00Z")
        val found = checkNotNull(loader.load()).runsBetween(start, start + hours.hours, origin = midnight)
        return List(found.runs.size) { run ->
            val day = found.serviceDay(run)
            val daysLater = (day.toEpochDays() - LocalDate(2026, 12, 24).toEpochDays()).toInt()
            day to found.runs.starts[run] - daysLater * 24 * 3600
        }
    }
}
