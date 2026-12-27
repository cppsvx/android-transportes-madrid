package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Walk 0-5, train 8-20-30, walk 30-32, and then a train at 40-50 or a Metro at 36-46, and a walk of 2. */
class LiveItineraryTest {
    private val origin = Instant.parse("2026-12-28T09:00:00Z")
    private val withTrain = Itinerary(
        listOf(walk(0, 5), ride(8, 20, 30), walk(30, 32), ride(40, 50), walk(50, 52)),
    )
    private val withMetro = Itinerary(
        listOf(walk(0, 5), ride(8, 20, 30), walk(30, 32), ride(36, 46, isTimed = false), walk(46, 48)),
    )

    @Test
    fun `without updates it is as planned`() {
        val legs = withTrain.withUpdates(emptyMap())

        assertEquals(withTrain.legs.map { LiveLeg(it) }, legs)
    }

    @Test
    fun `a delay moves the arrival and the walk after it, but not the walk before it`() {
        val legs = withTrain.withUpdates(mapOf(1 to update(0 to 5)))

        assertEquals(listOf(0 to 5, 13 to 35, 35 to 37, 40 to 50, 50 to 52), legs.minutes())
        assertEquals(listOf(false, true, false, false, false), legs.map { it.isLive })
        assertTrue(legs.all { it.problem == null })
    }

    @Test
    fun `a delay at the end arrives late`() {
        val legs = withTrain.withUpdates(mapOf(3 to update(1 to 6)))

        // Before the only stop that is known, the delay is the same.
        assertEquals(listOf(46 to 56, 56 to 58), legs.minutes().takeLast(2))
    }

    @Test
    fun `after a long delay the next train is missed, and what follows is not known`() {
        val legs = withTrain.withUpdates(mapOf(1 to update(0 to 9), 3 to update(0 to 0)))

        assertEquals(LegProblem.MISSED, legs[3].problem)
        assertEquals(50 to 52, legs.minutes().last())
        assertEquals(LegProblem.MISSED, LiveItinerary(legs).problem)
    }

    @Test
    fun `it is not missed if it is late too`() {
        val legs = withTrain.withUpdates(mapOf(1 to update(0 to 9), 3 to update(0 to 3)))

        assertNull(LiveItinerary(legs).problem)
        assertEquals(53 to 55, legs.minutes().last())
    }

    @Test
    fun `there is always another Metro`() {
        val late = withMetro.withUpdates(mapOf(1 to update(0 to 9)))
        val early = withMetro.withUpdates(mapOf(1 to update(2 to -3)))

        assertEquals(listOf(45 to 55, 55 to 57), late.minutes().takeLast(2))
        assertEquals(43 to 45, early.minutes().last().let { it.first to it.second })
        assertFalse(late[3].isLive)
        assertTrue(late.all { it.problem == null })
    }

    @Test
    fun `if the first vehicle leaves early, so does the user`() {
        val legs = withTrain.withUpdates(mapOf(1 to update(0 to -4, 1 to 0)))

        assertEquals(listOf(-4 to 1, 4 to 30), legs.minutes().take(2))
        assertNull(legs[1].problem)
    }

    @Test
    fun `a trip that is cancelled stops the journey`() {
        val legs = withTrain.withUpdates(mapOf(1 to RideUpdate(emptyMap(), isCancelled = true)))

        assertEquals(LegProblem.CANCELLED, legs[1].problem)
        assertEquals(withTrain.legs.drop(2).map { LiveLeg(it) }, legs.drop(2))
    }

    @Test
    fun `each stop has the delay of the last one that is known, and the time does not go back`() {
        val legs = withTrain.withUpdates(mapOf(1 to update(0 to 15, 2 to 1)))
        val times = (legs[1].expected as ItineraryLeg.Ride).calls.map { (it.departure - origin).inWholeMinutes }

        assertEquals(listOf(23L, 35L, 35L), times)
    }

    private fun update(vararg delays: Pair<Int, Int>) =
        RideUpdate(delays.associate { (position, minutes) -> position to minutes.minutes })

    private fun List<LiveLeg>.minutes() = map { it.expected.start.toMinute() to it.expected.end.toMinute() }

    private fun Instant.toMinute() = (this - origin).also { assertEquals(Duration.ZERO, it % 1.minutes) }
        .inWholeMinutes.toInt()

    private operator fun Duration.rem(other: Duration) = this - other * (this / other).toInt()

    private fun walk(start: Int, end: Int) =
        ItineraryLeg.Walk(from = null, to = null, metres = 100, origin + start.minutes, origin + end.minutes)

    private fun ride(vararg times: Int, isTimed: Boolean = true) = ItineraryLeg.Ride(
        route = Route(TransportMode.CERCANIAS, "C1", "C1", longName = null, colour = null, textColour = null),
        destination = null,
        directionId = null,
        calls = times.mapIndexed { index, minute ->
            val stop = Stop(TransportMode.CERCANIAS, "$index", null, "$index", null, 40.0, -3.0, null)
            StopCall(stop, origin + minute.minutes, origin + minute.minutes, index)
        },
        trip = if (isTimed) TripRef("trip", LocalDate(2026, 12, 28)) else null,
    )
}
