package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.parking.CarPark
import com.vxmad.transport.core.common.parking.CarParkDetails
import com.vxmad.transport.core.common.parking.FreeSpaces
import com.vxmad.transport.core.common.parking.FreeSpacesState
import com.vxmad.transport.core.common.parking.Parking
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import com.vxmad.transport.core.network.parking.CarParkCopy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ParkingRepositoryTest {
    private val clock = TestClock()
    private val copy = CarParkCopy(LocalDate(2026, 12, 27), listOf(carPark("5"), carPark("15"), carPark("3")))

    /** Null if there is no connection. */
    private var free: Map<String, Int>? = mapOf("5" to 427, "15" to 0)
    private var freeTime: Instant? = null
    private var requestCount = 0

    /** Null if there is no connection. */
    private var details: CarParkDetails? = CarParkDetails(listOf(rate("2")), hours = null)
    private val detailRequests = mutableListOf<String>()

    @Test
    fun `each car park has its free spaces, or none if it does not say them`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect()

        assertEquals(FreeSpacesState.LOADED, states.last().freeSpaces)
        assertEquals(listOf(427, 0, null), states.last().counts())
        assertEquals(LocalDate(2026, 12, 27), states.last().ratesFrom)
    }

    @Test
    fun `the car parks are there before the service answers`() = runTest(UnconfinedTestDispatcher()) {
        val first = collect().first()

        assertEquals(FreeSpacesState.LOADING, first.freeSpaces)
        assertEquals(listOf(null, null, null), first.counts())
    }

    @Test
    fun `the free spaces change every few minutes`() = runTest(UnconfinedTestDispatcher()) {
        val states = collect()
        free = mapOf("5" to 400)

        advanceTimeBy(121.seconds)

        assertEquals(listOf(400, null, null), states.last().counts())
        assertEquals(2, requestCount)
    }

    @Test
    fun `without a connection the car parks stay, and after a while the free spaces do not`() =
        runTest(UnconfinedTestDispatcher()) {
            val states = collect()
            free = null

            clock.now += 9.minutes
            advanceTimeBy(121.seconds)
            assertEquals(427, states.last().counts().first())

            clock.now += 10.minutes
            advanceTimeBy(121.seconds)
            assertEquals(FreeSpacesState.UNAVAILABLE, states.last().freeSpaces)
            assertEquals(listOf(null, null, null), states.last().counts())
        }

    @Test
    fun `an old number of a car park is not shown`() = runTest(UnconfinedTestDispatcher()) {
        freeTime = clock.now - 20.minutes

        assertEquals(listOf(null, null, null), collect().last().counts())
    }

    @Test
    fun `an answer without any number is not waited for`() = runTest(UnconfinedTestDispatcher()) {
        free = emptyMap()

        assertEquals(FreeSpacesState.UNAVAILABLE, collect().last().freeSpaces)
    }

    @Test
    fun `the user can ask for them now`() = runTest(UnconfinedTestDispatcher()) {
        val repository = repository()
        val states = collect(repository)
        free = mapOf("5" to 1)

        repository.refresh()

        assertEquals(1, states.last().counts().first())
    }

    @Test
    fun `the rates of an opened car park are those of today, and they are asked for once`() =
        runTest(UnconfinedTestDispatcher()) {
            clock.now += 3.days
            val repository = repository()
            val states = collect(repository)

            repeat(2) { repository.refreshDetails("15") }

            val (first, opened) = states.last().carParks
            assertEquals(listOf(rate("1")), first.carPark.rates)
            assertEquals(LocalDate(2026, 12, 27), first.ratesFrom)
            assertEquals(listOf(rate("2")), opened.carPark.rates)
            assertEquals(clock.now.toLocalDateTime(TimeZone.of("Europe/Madrid")).date, opened.ratesFrom)
            assertEquals(listOf("15"), detailRequests)
        }

    @Test
    fun `without new rates those of the copy stay, with their date`() = runTest(UnconfinedTestDispatcher()) {
        val repository = repository()
        val states = collect(repository)

        listOf(null, CarParkDetails(emptyList(), hours = null)).forEach {
            details = it
            repository.refreshDetails("15")

            assertEquals(listOf(rate("1")), states.last().carParks[1].carPark.rates)
            assertEquals(LocalDate(2026, 12, 27), states.last().carParks[1].ratesFrom)
        }
    }

    private fun Parking.counts() = carParks.map { it.freeSpaces?.count }

    private fun TestScope.collect(repository: ParkingRepository = repository()): List<Parking> {
        val states = mutableListOf<Parking>()
        repository.parking.onEach { states += it }.launchIn(backgroundScope)
        return states
    }

    private fun TestScope.repository() = ParkingRepository(
        copy = { copy },
        freeSpaces = {
            requestCount++
            val counts = free ?: throw IOException("No connection")
            counts.mapValues { FreeSpaces(it.value, freeTime ?: clock.now) }
        },
        details = { id, _ ->
            detailRequests += id
            details ?: throw IOException("No connection")
        },
        clock = clock,
        dispatcher = Dispatchers.Unconfined,
        refreshInterval = 2.minutes,
        scope = backgroundScope,
    )

    private fun rate(price: String) = ParkingRate(0, 1440, checkNotNull(Money.parse(price)), RateUnit.TOTAL)

    private fun carPark(id: String) =
        CarPark(id, "Car park $id", null, GeoPoint(40.4, -3.7), "Centro", listOf(rate("1")), hours = null)
}
