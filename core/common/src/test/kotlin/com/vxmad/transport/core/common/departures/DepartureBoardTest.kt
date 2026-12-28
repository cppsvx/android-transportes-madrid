package com.vxmad.transport.core.common.departures

import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.LiveDepartures
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class DepartureBoardTest {
    private val now = Instant.parse("2026-12-24T11:00:00Z")

    @Test
    fun `groups by line and destination, and the first to leave goes first`() {
        val board = board(
            departure("C4a", "Parla", 9),
            departure("C1", "Aeropuerto", 5),
            departure("C4a", "Parla", 2),
            departure("C4a", "Alcobendas", 7),
        )

        assertEquals(
            listOf("C4a Parla [2, 9]", "C1 Aeropuerto [5]", "C4a Alcobendas [7]"),
            board.directions.single().lines.map(::describe),
        )
    }

    @Test
    fun `several routes with the same name are one line`() {
        val board = board(
            departure("C1", "Aeropuerto", 5, routeId = "10T1"),
            departure("C1", "Aeropuerto", 15, routeId = "10T2"),
        )

        assertEquals(listOf("C1 Aeropuerto [5, 15]"), board.directions.single().lines.map(::describe))
    }

    @Test
    fun `routes without a name are different lines`() {
        val board = board(
            departure(null, "Sol", 5, routeId = "1"),
            departure(null, "Sol", 6, routeId = "2"),
        )

        assertEquals(2, board.directions.single().lines.size)
    }

    @Test
    fun `what has left is not there, and a late train that has not left is`() {
        val board = board(
            departure("C1", "Aeropuerto", -1),
            departure("C2", "Guadalajara", -10, delay = 12),
            departure("C3", "Aranjuez", 3, delay = -4),
            departure("C5", "Humanes", 0),
        )

        val lines = board.directions.single().lines
        assertEquals(listOf("C5 Humanes [0]", "C2 Guadalajara [2]"), lines.map(::describe))
        assertEquals(12.minutes, lines.last().departures.single().delay)
    }

    @Test
    fun `a delay can change the order`() {
        val board = board(
            departure("C1", "Aeropuerto", 5, delay = 20),
            departure("C1", "Aeropuerto", 15),
        )

        assertEquals(listOf("C1 Aeropuerto [15, 25]"), board.directions.single().lines.map(::describe))
    }

    @Test
    fun `a departure without prediction keeps its time, and is not live`() {
        val departure = board(departure("C1", "Aeropuerto", 5)).directions.single().lines.single().departures.single()

        assertEquals(now + 5.minutes, departure.time)
        assertNull(departure.predicted)
        assertNull(departure.delay)
    }

    @Test
    fun `cancelled departures stay, and do not take the place of the others`() {
        val board = toBoard(
            maxPerLine = 2,
            departure("C1", "Aeropuerto", 5, isCancelled = true),
            departure("C1", "Aeropuerto", 10),
            departure("C1", "Aeropuerto", 15, isCancelled = true),
            departure("C1", "Aeropuerto", 20),
            departure("C1", "Aeropuerto", 25, isCancelled = true),
            departure("C1", "Aeropuerto", 30),
        )

        val departures = board.directions.single().lines.single().departures
        assertEquals(listOf(5L, 10L, 15L, 20L), departures.map { (it.time - now).inWholeMinutes })
        assertEquals(listOf(true, false, true, false), departures.map { it.isCancelled })
    }

    @Test
    fun `there is one group per direction, with its destinations`() {
        val board = board(
            departure("27", "Plaza Castilla", 4, direction = 1),
            departure("27", "Embajadores", 6, direction = 0),
            departure("45", "Plaza Castilla", 8, direction = 1),
            departure("45", "Legazpi", 9, direction = 0),
        )

        assertEquals(listOf(0, 1), board.directions.map { it.directionId })
        assertEquals(
            listOf(listOf("Embajadores", "Legazpi"), listOf("Plaza Castilla")),
            board.directions.map { it.destinations },
        )
    }

    @Test
    fun `an added trip goes with its line, or in every direction if nothing says which`() {
        val board = board(
            departure("27", "Plaza Castilla", 4, direction = null),
            departure("27", "Plaza Castilla", 9, direction = 1),
            departure("27", "Embajadores", 6, direction = 0),
            departure(null, null, 1, direction = null, routeId = null),
        )

        assertEquals(
            listOf(
                listOf("null null [1]", "27 Embajadores [6]"),
                listOf("null null [1]", "27 Plaza Castilla [4, 9]"),
            ),
            board.directions.map { it.lines.map(::describe) },
        )
    }

    @Test
    fun `a line that goes to the same place in both directions has its departures in each one`() {
        val board = toBoard(
            maxPerLine = 2,
            departure("455", "Getafe", 3, direction = 1),
            departure("455", "Getafe", 5, direction = 0),
            departure("455", "Getafe", 8, direction = 1),
            departure("455", "Getafe", 12, direction = 0),
        )

        assertEquals(listOf("455 Getafe [5, 12]"), board.lines(0).map(::describe))
        assertEquals(listOf("455 Getafe [3, 8]"), board.lines(1).map(::describe))
        assertEquals("one row in all", listOf("455 Getafe [3, 5]"), board.lines().map(::describe))
    }

    @Test
    fun `an added trip is in both directions if its line goes to the same place in both`() {
        val board = board(
            departure("455", "Getafe", 3, direction = 1),
            departure("455", "Getafe", 5, direction = 0),
            departure("455", "Getafe", 7, direction = null),
        )

        assertEquals(listOf("455 Getafe [5, 7]"), board.lines(0).map(::describe))
        assertEquals(listOf("455 Getafe [3, 7]"), board.lines(1).map(::describe))
        assertEquals(listOf("455 Getafe [3, 5, 7]"), board.lines().map(::describe))
    }

    @Test
    fun `gives the lines of one direction, or of all in order and without repeating them`() {
        val board = board(
            departure("27", "Embajadores", 6, direction = 0),
            departure("27", "Plaza Castilla", 4, direction = 1),
            departure(null, null, 5, direction = null, routeId = null),
        )
        val all = listOf("27 Plaza Castilla [4]", "null null [5]", "27 Embajadores [6]")

        assertEquals(all, board.lines().map(::describe))
        assertEquals(listOf("null null [5]", "27 Embajadores [6]"), board.lines(0).map(::describe))
        assertEquals("nothing leaves in it", all, board.lines(7).map(::describe))
    }

    @Test
    fun `without departures there are no directions, and the state of real time is kept`() {
        val board = LiveDepartures(emptyList(), RealTimeState.UNAVAILABLE).toBoard(now, maxPerLine = 3)

        assertTrue(board.directions.isEmpty())
        assertEquals(RealTimeState.UNAVAILABLE, board.realTime)
    }

    private fun board(vararg departures: LiveDeparture) = toBoard(maxPerLine = 3, *departures)

    private fun toBoard(maxPerLine: Int, vararg departures: LiveDeparture) =
        LiveDepartures(departures.toList(), RealTimeState.LIVE).toBoard(now, maxPerLine)

    private fun describe(line: LineDepartures) =
        "${line.route?.shortName} ${line.destination} ${line.departures.map { (it.time - now).inWholeMinutes }}"

    /** [minutes] are from [now] to the time of the timetable. */
    private fun departure(
        line: String?,
        destination: String?,
        minutes: Int,
        delay: Int? = null,
        isCancelled: Boolean = false,
        direction: Int? = null,
        routeId: String? = line,
    ) = LiveDeparture(
        tripId = "$line-$destination-$minutes",
        serviceDay = LocalDate(2026, 12, 24),
        route = routeId?.let { Route(TransportMode.CERCANIAS, it, line, null, null, null) },
        destination = destination,
        directionId = direction,
        stopSequence = 1,
        scheduled = now + minutes.minutes,
        predicted = delay?.let { now + (minutes + it).minutes },
        isCancelled = isCancelled,
    )
}
