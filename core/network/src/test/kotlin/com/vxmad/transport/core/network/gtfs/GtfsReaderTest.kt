package com.vxmad.transport.core.network.gtfs

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Uses the tables in `src/test/resources/gtfs`: one route in Madrid (`10…`) and one in Valencia (`40…`). */
class GtfsReaderTest {
    private val result = Recorder()
    private val errors = mutableListOf<GtfsRowError>()

    @Test
    fun `reads the routes and trips, without the padding of Renfe`() {
        read(keepRoute = { it.startsWith("10") })

        assertEquals(
            listOf(GtfsRoute("10T0001C1", "C1", "Principe Pio   -Aeropuerto-T4", 2, 0x75B6E0, 0xFFFFFF)),
            result.routes,
        )
        assertEquals(
            listOf(
                GtfsTrip("M1", "10T0001C1", "LAB", headsign = null, directionId = 0, shapeId = "10_C1"),
                GtfsTrip("M2", "10T0001C1", "FES", headsign = "Aeropuerto T4", directionId = null, shapeId = null),
            ),
            result.trips,
        )
        assertEquals(emptyList<GtfsRowError>(), errors)
    }

    @Test
    fun `the times of a trip are in order, with blank times and times after midnight`() {
        read(keepRoute = { it.startsWith("10") })

        assertEquals(
            listOf(
                GtfsTripTimes(
                    "M1",
                    listOf(
                        GtfsStopTime("18000", 1, time("23:35:00"), time("23:36:00"), isPickupAllowed = true),
                        GtfsStopTime("18001", 2, arrival = null, departure = null, isPickupAllowed = true),
                        GtfsStopTime("17000", 3, time("24:10:00"), time("24:10:00"), isPickupAllowed = false),
                    ),
                ),
                GtfsTripTimes(
                    "M2",
                    listOf(GtfsStopTime("18000", 1, time("07:05:00"), time("07:05:00"), isPickupAllowed = true)),
                ),
            ),
            result.tripTimes,
        )
    }

    @Test
    fun `reads the calendar, its exceptions and the frequencies`() {
        read(keepRoute = { it.startsWith("10") })

        val workingDays = DayOfWeek.entries.toSet() - DayOfWeek.SATURDAY - DayOfWeek.SUNDAY
        assertEquals(
            listOf(GtfsCalendar("LAB", workingDays, LocalDate(2026, 12, 24), LocalDate(2027, 12, 31))),
            result.calendars,
        )
        val christmas = LocalDate(2026, 12, 25)
        assertEquals(
            listOf(GtfsCalendarDate("FES", christmas, isAdded = true), GtfsCalendarDate("LAB", christmas, false)),
            result.calendarDates,
        )
        assertEquals(listOf(GtfsFrequency("M2", time("07:00:00"), time("07:59:59"), 1920)), result.frequencies)
    }

    @Test
    fun `keeps only the stops in use and their stations`() {
        read(keepRoute = { it.startsWith("10") })

        assertEquals(listOf("18000", "18001", "17000", "EST1"), result.stops.map { it.id })
        assertEquals(
            GtfsStop(
                id = "18000",
                code = "18000",
                name = "Atocha",
                description = "Glorieta de Carlos V, 1",
                latitude = 40.406528,
                longitude = -3.690863,
                parentId = "EST1",
                isWheelchairAccessible = true,
            ),
            result.stops.first(),
        )
        assertEquals("Chamartín \"Clara Campoamor\"", result.stops[2].name)
        assertEquals(listOf(true, false, null, null), result.stops.map { it.isWheelchairAccessible })
    }

    @Test
    fun `the points of a shape are in order`() {
        read(keepRoute = { it.startsWith("10") })

        assertEquals(
            listOf(GtfsShape("10_C1", listOf(GtfsPoint(40.4065, -3.6909), GtfsPoint(40.4234, -3.6911)))),
            result.shapes,
        )
    }

    @Test
    fun `without a filter it reads every route`() {
        read()

        assertEquals(listOf("10T0001C1", "40T0002C1"), result.routes.map { it.id })
        assertEquals(setOf("M1", "M2", "V1"), result.tripTimes.map { it.tripId }.toSet())
    }

    @Test
    fun `a malformed stop is left out, with the line and the reason`() {
        val header = "stop_id,stop_name,stop_lat,stop_lon"
        read(
            "stops.txt" to lines(
                header,
                "18000,Atocha,40.4,-3.6",
                ",Sin código,40.4,-3.6",
                "2,,40.4,-3.6",
                "3,Tres,norte,-3.6",
                "4,Cuatro,140.4,-3.6",
                "5,Cinco,40.4",
                "6,\"Seis,40.4,-3.6",
                "18000,Repetida,40.4,-3.6",
                "17000,Chamartín,40.4,-3.6",
                "7,Chamart\uFFFDn,40.4,-3.6",
            ),
        )

        assertEquals(listOf("18000", "17000"), result.stops.map { it.id })
        assertEquals(
            listOf(
                GtfsRowError("stops.txt", 3, GtfsProblem.MissingValue("stop_id")),
                GtfsRowError("stops.txt", 4, GtfsProblem.MissingValue("stop_name")),
                GtfsRowError("stops.txt", 5, GtfsProblem.InvalidNumber("stop_lat", "norte")),
                GtfsRowError("stops.txt", 6, GtfsProblem.InvalidNumber("stop_lat", "140.4")),
                GtfsRowError("stops.txt", 7, GtfsProblem.WrongCellCount(expected = 4, actual = 3)),
                GtfsRowError("stops.txt", 8, GtfsProblem.UnclosedQuote),
                GtfsRowError("stops.txt", 9, GtfsProblem.DuplicateId("18000")),
                GtfsRowError("stops.txt", 11, GtfsProblem.InvalidText("stop_name", "Chamart\uFFFDn")),
            ),
            errors,
        )
    }

    @Test
    fun `each table names its own problems`() {
        read(
            "routes.txt" to lines("route_id,route_type,route_color", "A,2,", "B,2,rojo12", "C,tren,"),
            "trips.txt" to lines("route_id,service_id,trip_id", "A,LAB,T1", "Z,LAB,T2"),
            "frequencies.txt" to lines("trip_id,start_time,end_time,headway_secs", "T1,7:00:00,8:00:00,0"),
            "stop_times.txt" to lines(
                "trip_id,arrival_time,departure_time,stop_id,stop_sequence",
                "T1,7:61:00,7:00:00,18000,1",
            ),
            "calendar.txt" to lines(
                "service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date",
                "LAB,1,1,1,1,1,0,0,20261301,20271231",
            ),
            "calendar_dates.txt" to lines("service_id,date,exception_type", "LAB,20261225,3"),
        )

        assertEquals(
            listOf(
                GtfsRowError("routes.txt", 3, GtfsProblem.InvalidColour("route_color", "rojo12")),
                GtfsRowError("routes.txt", 4, GtfsProblem.InvalidNumber("route_type", "tren")),
                GtfsRowError("trips.txt", 3, GtfsProblem.UnknownReference("route_id", "Z")),
                GtfsRowError("frequencies.txt", 2, GtfsProblem.InvalidNumber("headway_secs", "0")),
                GtfsRowError("stop_times.txt", 2, GtfsProblem.InvalidTime("arrival_time", "7:61:00")),
                GtfsRowError("calendar.txt", 2, GtfsProblem.InvalidDate("start_date", "20261301")),
                GtfsRowError("calendar_dates.txt", 2, GtfsProblem.InvalidNumber("exception_type", "3")),
            ),
            errors,
        )
    }

    @Test
    fun `the optional tables can be missing`() {
        val optional = listOf("frequencies.txt", "calendar_dates.txt", "shapes.txt")
        read(*optional.map { it to null }.toTypedArray())

        assertEquals(3, result.trips.size)
        assertEquals(emptyList<GtfsShape>(), result.shapes)
    }

    @Test
    fun `a feed without a required table or column cannot be used`() {
        val table = assertThrows(GtfsException.MissingTable::class.java) { read("stops.txt" to null) }
        assertEquals("GTFS without stops.txt", table.message)

        val column = assertThrows(GtfsException.MissingColumn::class.java) {
            read("trips.txt" to lines("route_id,service_id", "A,LAB"))
        }
        assertEquals("trips.txt without the column trip_id", column.message)
    }

    @Test
    fun `a trip split in two places is not taken as two halves`() {
        val header = "trip_id,arrival_time,departure_time,stop_id,stop_sequence"
        val rows = listOf("M1,7:00:00,7:00:00,1,1", "M2,7:00:00,7:00:00,1,1", "M1,7:05:00,7:05:00,2,2")

        val error = assertThrows(GtfsException.NotGrouped::class.java) {
            read("stop_times.txt" to lines(header, *rows.toTypedArray()))
        }
        assertEquals("M1", error.id)
    }

    /** Reads the fixtures, with some tables [replaced] or, if they are null, removed. */
    private fun read(vararg replaced: Pair<String, String?>, keepRoute: (String) -> Boolean = { true }) {
        val changes = replaced.toMap()
        val files = GtfsFiles { table ->
            if (table in changes) changes[table]?.byteInputStream() else javaClass.getResourceAsStream("/gtfs/$table")
        }
        GtfsReader(files, keepRoute, errors::add).read(result)
    }

    private fun lines(vararg lines: String) = lines.joinToString("\n")

    private fun time(text: String) = requireNotNull(GtfsTime.parse(text))

    private class Recorder : GtfsHandler {
        val routes = mutableListOf<GtfsRoute>()
        val trips = mutableListOf<GtfsTrip>()
        val frequencies = mutableListOf<GtfsFrequency>()
        val tripTimes = mutableListOf<GtfsTripTimes>()
        val calendars = mutableListOf<GtfsCalendar>()
        val calendarDates = mutableListOf<GtfsCalendarDate>()
        val stops = mutableListOf<GtfsStop>()
        val shapes = mutableListOf<GtfsShape>()

        override fun onRoute(route: GtfsRoute) = routes.plusAssign(route)
        override fun onTrip(trip: GtfsTrip) = trips.plusAssign(trip)
        override fun onFrequency(frequency: GtfsFrequency) = frequencies.plusAssign(frequency)
        override fun onTripTimes(times: GtfsTripTimes) = tripTimes.plusAssign(times)
        override fun onCalendar(calendar: GtfsCalendar) = calendars.plusAssign(calendar)
        override fun onCalendarDate(date: GtfsCalendarDate) = calendarDates.plusAssign(date)
        override fun onStop(stop: GtfsStop) = stops.plusAssign(stop)
        override fun onShape(shape: GtfsShape) = shapes.plusAssign(shape)
    }
}
