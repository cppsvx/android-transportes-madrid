package com.vxmad.transport.core.common.planner

import com.vxmad.transport.core.common.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

private const val HOUR = 3600
private const val MINUTE = 60

/** The stops are on a line, 5 km apart, so nobody can walk between them. */
class JourneySearchTest {
    private val places = List(6) { GeoPoint(40.0, -3.7 + it * 0.0587) }
    private val allDay = OpeningHours(listOf(-48 * HOUR..48 * HOUR))

    @Test
    fun `takes the first trip that arrives, and leaves just in time`() {
        val search = search(listOf(pattern(0 to 0, 1 to 10, 2 to 20)), 0 to 30, 0 to 60)

        val journey = search.find(request(0, 2, time = 0)).first()

        assertEquals(30 * MINUTE, journey.start)
        assertEquals(50 * MINUTE, journey.end)
        assertEquals(1, journey.rideCount)
    }

    @Test
    fun `gives the later trips too, without repeating any`() {
        val search = search(listOf(pattern(0 to 0, 2 to 20)), 0 to 30, 0 to 60, 0 to 90)

        val journeys = search.find(request(0, 2, time = 0))

        assertEquals(listOf(30, 60, 90), journeys.map { it.start / MINUTE })
    }

    @Test
    fun `an express trip that overtakes another one arrives first`() {
        val slow = pattern(0 to 0, 1 to 40, 2 to 80)
        val express = pattern(0 to 0, 1 to 10, 2 to 20)
        val search = search(listOf(slow, express), 0 to 0, 1 to 15)

        assertEquals(35 * MINUTE, search.find(request(0, 2, time = 0)).first().end)
    }

    @Test
    fun `changes only if there is time for it`() {
        val patterns = listOf(pattern(0 to 0, 1 to 10), pattern(1 to 0, 2 to 10))
        // The first one leaves a minute after people arrive, which is not enough.
        val search = search(patterns, 0 to 0, 1 to 11, 1 to 40)

        val journey = search.find(request(0, 2, time = 0)).single()

        assertEquals(50 * MINUTE, journey.end)
        assertEquals(2, journey.rideCount)
    }

    @Test
    fun `for an arrival, it leaves as late as possible`() {
        val patterns = listOf(pattern(0 to 0, 1 to 10), pattern(1 to 0, 2 to 10))
        val search = search(patterns, 0 to 0, 0 to 20, 0 to 30, 1 to 40, 1 to 60)

        val journeys = search.find(request(0, 2, time = 55, isArrival = true))

        val best = journeys.first()
        assertEquals(20 * MINUTE, best.start)
        assertEquals(50 * MINUTE, best.end)
        assertTrue(journeys.all { it.end <= 55 * MINUTE })
        assertEquals(listOf(0, 1), best.legs.filterIsInstance<FoundLeg.Ride>().map { it.pattern.stops.first() })
    }

    @Test
    fun `nobody boards or gets off where it is not allowed`() {
        val builder = StopPatternBuilder()
        builder.add(0, arrival = 0, departure = 0, isBoardable = true)
        builder.add(1, arrival = null, departure = null, isBoardable = true)
        builder.add(2, arrival = 20 * MINUTE, departure = 20 * MINUTE, isBoardable = false)
        builder.add(3, arrival = 30 * MINUTE, departure = 30 * MINUTE, isBoardable = false)
        val search = search(listOf(builder.build()), 0 to 0)

        assertTrue(search.find(request(0, 1, time = 0)).isEmpty())
        assertTrue(search.find(request(1, 3, time = 0)).isEmpty())
        assertTrue(search.find(request(2, 3, time = 0)).isEmpty())
        assertEquals(1, search.find(request(0, 3, time = 0)).size)
    }

    @Test
    fun `a stop whose time goes back is not used`() {
        val builder = StopPatternBuilder()
        builder.add(0, arrival = 0, departure = 0, isBoardable = true)
        builder.add(1, arrival = 20, departure = 30, isBoardable = true)
        builder.add(2, arrival = 10, departure = 10, isBoardable = true)
        builder.add(3, arrival = 40, departure = 40, isBoardable = false)

        val pattern = builder.build()

        assertEquals(listOf(0, 20, 30, 40), pattern.arrivals.toList())
        assertEquals(listOf(false, true, false, true), pattern.canAlight.toList())
        assertEquals(listOf(true, true, false, false), pattern.canBoard.toList())
        assertTrue(builder.isEmpty)
    }

    @Test
    fun `a journey with hours of waiting is not offered after a good one`() {
        val patterns = listOf(pattern(0 to 0, 2 to 20), pattern(0 to 0, 1 to 10), pattern(1 to 0, 2 to 10))
        val search = search(patterns, 0 to 0, 1 to 5, 2 to 300)

        assertEquals(20 * MINUTE, search.find(request(0, 2, time = 0)).single().end)
        assertEquals("The only way", 310 * MINUTE, search.find(request(0, 2, time = 1)).single().end)
    }

    @Test
    fun `a trip that goes too fast is not possible`() {
        // At 120 km/h, 5 km are two minutes and a half.
        assertTrue(pattern(0 to 0, 1 to 5, 2 to 10).isPossible(places))
        assertTrue("The minutes are rounded", pattern(0 to 0, 1 to 2, 2 to 5).isPossible(places))
        assertFalse(pattern(0 to 0, 1 to 0).isPossible(places))
        assertFalse("Slow at first", pattern(0 to 0, 1 to 60, 2 to 61).isPossible(places))
        assertFalse("A little too fast all the time", pattern(0 to 0, 1 to 2, 2 to 4, 3 to 6).isPossible(places))
    }

    @Test
    fun `without a timetable, it counts the wait and respects the opening hours`() {
        val line = estimatedPattern(intArrayOf(0, 1, 2), places)
        val search = JourneySearch(
            TransitNetwork(places, patterns = emptyList(), untimedPatterns = listOf(line)),
            TripRuns(IntArray(0), IntArray(0)),
            OpeningHours(listOf(6 * HOUR..25 * HOUR)),
        )

        val byDay = search.find(request(0, 2, time = 10 * 60)).single()
        assertEquals(10 * HOUR + UNTIMED_WAIT_SECONDS, byDay.start)
        assertEquals(line.arrivals.last(), byDay.duration)
        assertEquals(6 * HOUR, search.find(request(0, 2, time = 3 * 60)).single().start)
        assertTrue(search.find(request(0, 2, time = 26 * 60)).isEmpty())

        val arriving = search.find(request(0, 2, time = 10 * 60, isArrival = true)).single()
        assertEquals(10 * HOUR, arriving.end)
    }

    @Test
    fun `a circular line without a timetable goes on after its first station`() {
        val pattern = estimatedPattern(intArrayOf(0, 1, 2, 3, 0), places)
        val search = JourneySearch(
            TransitNetwork(places, patterns = emptyList(), untimedPatterns = listOf(pattern)),
            TripRuns(IntArray(0), IntArray(0)),
            allDay,
        )

        assertEquals(1, search.find(request(3, 1, time = 0)).first().rideCount)
    }

    @Test
    fun `a train of a timetable after one without it does not make people leave too early`() {
        val network = TransitNetwork(
            places,
            patterns = listOf(pattern(1 to 0, 2 to 10)),
            untimedPatterns = listOf(estimatedPattern(intArrayOf(0, 1), places)),
        )
        val search = JourneySearch(network, TripRuns(intArrayOf(0), intArrayOf(5 * HOUR)), allDay)

        val journey = search.find(request(0, 2, time = 0)).single()

        assertEquals(5 * HOUR - CHANGE_SECONDS, journey.legs.first().end)
    }

    @Test
    fun `near places can be reached on foot`() {
        val search = search(listOf(pattern(0 to 0, 2 to 20)), 0 to 30)
        val near = GeoPoint(40.005, -3.7)

        val journey = search.find(SearchRequest(places[0], near, time = 100)).single()

        val walk = journey.legs.single() as FoundLeg.Walk
        assertEquals(723.0, walk.metres.toDouble(), 5.0)
        assertEquals(100, walk.start)
        val arriving = search.find(SearchRequest(places[0], near, time = 5000, isArrival = true)).single()
        assertEquals(5000, arriving.end)
    }

    @Test
    fun `the change can be on foot`() {
        val withNeighbour = places + GeoPoint(40.002, -3.7 + 0.0587)
        val patterns = listOf(pattern(0 to 0, 1 to 10), pattern(6 to 0, 2 to 10))
        val search = search(patterns, 0 to 0, 1 to 30, places = withNeighbour)

        val walk = search.find(request(0, 2, time = 0)).single().legs[1] as FoundLeg.Walk

        assertEquals(1 to 6, walk.from to walk.to)
        assertTrue("${walk.metres} m", walk.metres in 280..300)
    }

    @Test
    fun `who does not want to change waits longer for a direct trip`() {
        val patterns = listOf(pattern(0 to 0, 2 to 30), pattern(0 to 0, 1 to 10), pattern(1 to 0, 2 to 10))
        val search = search(patterns, 0 to 0, 1 to 0, 2 to 12)
        fun rides(limits: SearchLimits) =
            search.find(SearchRequest(places[0], places[2], time = 0, limits = limits)).map { it.rideCount }

        assertEquals(listOf(2, 1), rides(SearchLimits()))
        assertEquals(listOf(1), rides(SearchLimits(secondsPerChange = 15 * MINUTE)))
    }

    @Test
    fun `who does not want to walk changes without leaving the stop`() {
        val withNeighbour = places + GeoPoint(40.002, -3.7 + 0.0587)
        val patterns = listOf(pattern(0 to 0, 1 to 10), pattern(6 to 0, 2 to 10), pattern(1 to 0, 2 to 10))
        val search = search(patterns, 0 to 0, 1 to 30, 2 to 40, places = withNeighbour)
        fun walked(limits: SearchLimits) =
            search.find(SearchRequest(places[0], places[2], time = 0, limits = limits)).first()
                .legs.any { it is FoundLeg.Walk }

        assertTrue(walked(SearchLimits()))
        assertFalse(walked(SearchLimits(changeMetres = 200)))
    }

    @Test
    fun `without steps, people get on, change and get off only at accessible stops`() {
        // To the stop 3 there is a fast way that changes at 1, and a slow one that changes at 2.
        val patterns = listOf(
            pattern(0 to 0, 1 to 10, 2 to 20),
            pattern(1 to 0, 3 to 10),
            pattern(2 to 0, 3 to 10),
        )
        val runs = arrayOf(0 to 0, 1 to 15, 2 to 40)
        fun changes(isArrival: Boolean, vararg accessible: Int): List<Int> {
            val time = if (isArrival) 60 * MINUTE else 0
            val request = SearchRequest(places[0], places[3], time, isArrival, SearchLimits(isStepFree = true))
            return search(patterns, *runs, accessibleStops = accessible.toSet()).find(request).map { it.changeStop() }
        }

        assertEquals(1, search(patterns, *runs).find(request(0, 3, time = 0)).first().changeStop())
        for (isArrival in listOf(false, true)) {
            // The train still passes by the stop 1.
            assertEquals(listOf(2), changes(isArrival, 0, 2, 3))
            assertEquals(emptyList<Int>(), changes(isArrival, 0, 3))
            assertEquals(emptyList<Int>(), changes(isArrival, 1, 2, 3))
            assertEquals(emptyList<Int>(), changes(isArrival, 0, 1, 2))
            assertEquals("The operator says nothing", emptyList<Int>(), changes(isArrival))
        }
    }

    @Test
    fun `without steps, it walks to a further stop if it is accessible`() {
        val withNeighbour = places + GeoPoint(40.004, -3.7)
        val patterns = listOf(pattern(0 to 0, 2 to 10), pattern(6 to 0, 2 to 30))
        val search = search(patterns, 0 to 10, 1 to 10, places = withNeighbour, accessibleStops = setOf(2, 6))
        val request = SearchRequest(places[0], places[2], time = 0, limits = SearchLimits(isStepFree = true))

        val walk = search.find(request).single().legs.first() as FoundLeg.Walk

        assertEquals(6, walk.to)
    }

    @Test
    fun `a search can be stopped`() {
        val search = search(listOf(pattern(0 to 0, 2 to 20)), 0 to 30, 0 to 60)
        var steps = 0

        val stopped = runCatching {
            search.find(request(0, 2, time = 0)) { if (++steps == 2) error("Stop") }
        }

        assertEquals("Stop", stopped.exceptionOrNull()?.message)
    }

    @Test
    fun `there is no journey without trips`() {
        assertTrue(search(emptyList()).find(request(0, 5, time = 0)).isEmpty())
    }

    /** Compares it with a search that is slow but simple, in networks made by chance. */
    @Test
    fun `it finds the same arrivals as trying everything`() {
        var found = 0
        repeat(300) { seed ->
            val random = Random(seed)
            val patterns = List(8) { random.pattern() }
            val runs = List(30) { random.nextInt(patterns.size) to random.nextInt(180) }
            val search = search(patterns, *runs.toTypedArray())
            val (from, to) = places.indices.shuffled(random)

            val expected = earliestArrival(patterns, runs, from, to, time = 0)
            val journeys = search.find(request(from, to, time = 0))

            // Saving a little time is not worth a change, so it can arrive a bit later.
            if (expected == null) {
                assertTrue("seed $seed", journeys.isEmpty())
            } else {
                found++
                assertTrue("seed $seed", journeys.first().end in expected..expected + 4 * 180)
                journeys.forEach { assertIsPossible(it) }
                val latest = journeys.first()
                val arriving = search.find(SearchRequest(places[from], places[to], latest.end, isArrival = true))
                assertTrue("seed $seed", arriving.first().start >= latest.start - 4 * 180)
                arriving.forEach { assertIsPossible(it) }
            }
        }
        assertTrue("Only $found networks had a journey", found > 100)
    }

    private fun FoundJourney.changeStop() = (legs.first() as FoundLeg.Ride).let { it.pattern.stops[it.alight] }

    private fun assertIsPossible(journey: FoundJourney) {
        assertTrue(journey.legs.zipWithNext().all { (leg, next) -> next.start - leg.end >= CHANGE_SECONDS })
        assertFalse(journey.legs.isEmpty())
        journey.legs.filterIsInstance<FoundLeg.Ride>().forEach {
            assertTrue(it.board < it.alight && it.pattern.canBoard[it.board] && it.pattern.canAlight[it.alight])
        }
    }

    private fun earliestArrival(
        patterns: List<StopPattern>,
        runs: List<Pair<Int, Int>>,
        from: Int,
        to: Int,
        time: Int,
    ): Int? {
        val ready = IntArray(places.size) { Int.MAX_VALUE }
        val arrived = IntArray(places.size) { Int.MAX_VALUE }
        ready[from] = time
        repeat(5) {
            val before = ready.copyOf()
            runs.forEach { (number, minutes) ->
                val pattern = patterns[number]
                val start = minutes * MINUTE
                var isOn = false
                pattern.stops.forEachIndexed { position, stop ->
                    if (isOn) {
                        arrived[stop] = minOf(arrived[stop], start + pattern.arrivals[position])
                        ready[stop] = minOf(ready[stop], arrived[stop] + CHANGE_SECONDS)
                    }
                    if (before[stop] <= start + pattern.departures[position]) isOn = true
                }
            }
        }
        return arrived[to].takeIf { it != Int.MAX_VALUE }
    }

    private fun Random.pattern(): StopPattern {
        var minutes = 0
        val stops = places.indices.shuffled(this).take(nextInt(2, 5))
        return pattern(*stops.map { it to minutes.also { minutes += nextInt(1, 20) } }.toTypedArray())
    }

    /** Pairs of a stop and its minute. */
    private fun pattern(vararg calls: Pair<Int, Int>): StopPattern {
        val builder = StopPatternBuilder()
        calls.forEachIndexed { index, (stop, minute) ->
            builder.add(stop, minute * MINUTE, minute * MINUTE, isBoardable = index < calls.lastIndex)
        }
        return builder.build()
    }

    /** The [runs] are pairs of a pattern and the minute when it starts. */
    private fun search(
        patterns: List<StopPattern>,
        vararg runs: Pair<Int, Int>,
        places: List<GeoPoint> = this.places,
        accessibleStops: Set<Int> = emptySet(),
    ) = JourneySearch(
        TransitNetwork(places, patterns, untimedPatterns = emptyList(), accessibleStops),
        TripRuns(
            patterns = IntArray(runs.size) { runs[it].first },
            starts = IntArray(runs.size) { runs[it].second * MINUTE },
        ),
        allDay,
    )

    /** [time] is in minutes. */
    private fun request(from: Int, to: Int, time: Int, isArrival: Boolean = false) =
        SearchRequest(places[from], places[to], time * MINUTE, isArrival)
}
