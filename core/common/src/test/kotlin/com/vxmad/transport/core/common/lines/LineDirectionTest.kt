package com.vxmad.transport.core.common.lines

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * C5, C8a and 632 have the stops and the number of trips of the feeds of Renfe and CRTM of
 * 2026-12-25. The identifiers are the names, to read them better.
 */
class LineDirectionTest {
    @Test
    fun `C5 has its whole line in both directions, although Renfe does not give them`() {
        val line = stops(
            "Móstoles-El Soto, Móstoles, Las Retamas, Alcorcón, San José de Valderas, Cuatro Vientos, Las Águilas, " +
                "Maestra Justa Freire, Aluche, Laguna, Embajadores, Atocha, Méndez Álvaro, Doce de Octubre, " +
                "Orcasitas, Puente Alcocer, Villaverde Alto, Zarzaquemada, Leganés, Parque Polvoranca, La Serna, " +
                "Fuenlabrada, Humanes",
        )
        val back = line.reversed()
        val directions = lineDirections(
            trips(1864, line) +
                trips(1818, back) +
                trips(1431, back.between("Fuenlabrada", "Móstoles-El Soto")) +
                trips(1383, line.between("Móstoles-El Soto", "Fuenlabrada")) +
                trips(220, line.between("Móstoles-El Soto", "Atocha")) +
                trips(220, back.between("Atocha", "Móstoles-El Soto")) +
                trips(126, back.between("Humanes", "Villaverde Alto")) +
                trips(124, line.between("Villaverde Alto", "Humanes")) +
                trips(102, line.between("Villaverde Alto", "Fuenlabrada")) +
                trips(100, back.between("Fuenlabrada", "Villaverde Alto")) +
                trips(17, back.between("Humanes", "Fuenlabrada")) +
                trips(9, line.between("Atocha", "Humanes")) +
                trips(2, line.between("Fuenlabrada", "Humanes")),
        )

        assertEquals(listOf(listOf(back), listOf(line)), directions.map { it.stops })
        assertEquals(listOf(0, 1), directions.map { it.id })
        assertEquals(listOf(3712, 3704), directions.map { it.trips.size })
        // Almost half of the trains start at Fuenlabrada, and not at Humanes.
        assertEquals(listOf("Fuenlabrada", "Móstoles-El Soto"), directions.map { it.mainStopId })
    }

    @Test
    fun `C8a has the branch that only shares one station with the rest`() {
        val line = stops(
            "Chamartín, Ramón y Cajal, Mirasierra, Pitis, Pinar de las Rozas, Las Matas, Torrelodones, Galapagar, " +
                "Villalba, San Yago, Las Zorreras, El Escorial",
        )
        val branch = stops("El Escorial, Zarzalejo, Robledo de Chavela, Santa María de la Alameda")
        val directions = lineDirections(
            trips(570, line) +
                trips(534, line.reversed()) +
                trips(96, branch.reversed()) +
                trips(77, branch) +
                trips(19, line.reversed().between("Villalba", "Chamartín")),
        )

        assertEquals(
            listOf(listOf(line, branch), listOf(line.reversed(), branch.reversed())),
            directions.map { it.stops },
        )
    }

    @Test
    fun `632 has its two branches in each direction`() {
        val shared = stops(
            "Urb. Los Olmos, Est. La Navata, Ermita, Sol, Urb. Carranza, Centro de Salud, San Gregorio, Mercado, " +
                "Cementerio Viejo, Colegio, Instituto, Urb. Congosto, Urb. El Guijo",
        )
        val sharedBack = stops(
            "Urb. El Guijo, Urb. Congosto B, Instituto B, La Herradura, Cementerio B, Mercado B, San Gregorio B, " +
                "Centro de Salud B, Urb. Carranza B, Sol B, Ermita B, Est. La Navata B, Los Olmos B",
        )
        val long = listOf("Moncloa") + shared + stops("Colonia España, Segovia, Colón")
        val longBack = stops("Colón, Ciudad Real, Colonia España B") + sharedBack + "Moncloa"
        val directions = lineDirections(
            trips(55, listOf("Moncloa") + shared, directionId = 0) +
                trips(35, long, directionId = 0) +
                trips(4, listOf("Paseo Moret") + shared, directionId = 0) +
                trips(55, sharedBack + "Moncloa", directionId = 1) +
                trips(35, longBack, directionId = 1) +
                trips(4, sharedBack + "Paseo Moret", directionId = 1) +
                trips(4, longBack.between("Mercado B", "Moncloa"), directionId = 1),
        )

        assertEquals(
            listOf(
                listOf(long, listOf("Paseo Moret") + shared),
                listOf(longBack, sharedBack + "Paseo Moret"),
            ),
            directions.map { it.stops },
        )
    }

    @Test
    fun `trips that skip stops are not a branch, and those that go by other stops are`() {
        val directions = lineDirections(
            trips(5, stops("A, B, C, D, E")) + trips(9, stops("A, C, E")) + trips(2, stops("A, B, X, E")),
        )

        assertEquals(listOf(listOf(stops("A, B, C, D, E"), stops("A, B, X, E"))), directions.map { it.stops })
    }

    @Test
    fun `a circular line whose trips start at different stops is one branch`() {
        val directions = lineDirections(
            trips(11, stops("A, B, C, D, E"), directionId = 1) + trips(1, stops("D, E, A, B, C"), directionId = 1),
        )

        assertEquals(listOf(listOf(stops("A, B, C, D, E"))), directions.map { it.stops })
        assertEquals(1, directions.single().id)
    }

    @Test
    fun `a line can go twice by the same stop`() {
        val loop = stops("A, B, C, D, B, A")

        val directions = lineDirections(trips(3, loop) + trips(1, stops("B, C, D, B")))

        assertEquals(listOf(listOf(loop)), directions.map { it.stops })
    }

    @Test
    fun `the inferred directions keep their numbers when the most used one changes`() {
        val line = stops("A, B, C")
        fun directionsOf(there: Int, back: Int) =
            lineDirections(trips(there, line) + trips(back, line.reversed())).map { it.stops.single() }

        assertEquals(listOf(line, line.reversed()), directionsOf(there = 2, back = 1))
        assertEquals(listOf(line, line.reversed()), directionsOf(there = 1, back = 2))
    }

    @Test
    fun `without real trips there are no directions`() {
        assertEquals(emptyList<LineDirection>(), lineDirections(emptyList()))
        assertEquals(emptyList<LineDirection>(), lineDirections(trips(58, listOf("Cercedilla"))))
    }

    @Test
    fun `nobody can get on at the end of the line`() {
        assertEquals(setOf("A", "B"), lineDirections(trips(1, stops("A, B, C"))).single().boardableStopIds)
    }

    @Test
    fun `the path of a branch is the most used one of its whole trips`() {
        val line = stops("A, B, C, D")
        val branch = stops("A, B, X")
        val direction = lineDirections(
            trips(2, line, directionId = 0, pathKey = 1) +
                trips(3, line, directionId = 0, pathKey = 2) +
                // They are more, but they do not reach the end.
                trips(9, stops("A, B, C"), directionId = 0, pathKey = 3) +
                trips(4, branch, directionId = 0),
        ).single()

        assertEquals(listOf(LineBranch(line, pathKey = 2), LineBranch(branch, pathKey = null)), direction.branches)
    }

    private val LineDirection.stops get() = branches.map { it.stopIds }

    private fun stops(names: String) = names.split(", ")

    private fun List<String>.between(first: String, last: String) = subList(indexOf(first), indexOf(last) + 1)

    private fun trips(
        count: Int,
        stopIds: List<String>,
        directionId: Int? = null,
        pathKey: Long? = null,
    ): List<LineTrip> {
        val calls = stopIds.mapIndexed { index, id ->
            TripCall(id, departureOffset = index * 60, isBoardable = index < stopIds.lastIndex)
        }
        val pattern = TripPattern(calls)
        return List(count) { LineTrip(pattern, everyMonday, directionId, startTime = it, pathKey) }
    }

    private val everyMonday = ServiceDays(setOf(DayOfWeek.MONDAY), LocalDate(2026, 12, 1), LocalDate(2027, 1, 31))
}
