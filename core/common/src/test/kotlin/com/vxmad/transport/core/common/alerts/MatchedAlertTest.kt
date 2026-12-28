package com.vxmad.transport.core.common.alerts

import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class MatchedAlertTest {
    private val now = Instant.parse("2026-12-27T12:00:00Z")
    private val routes = listOf(route("5a", "C5"), route("5b", "C5"), route("9", "C9"), route("x", null))
    private val stops = listOf("atocha", "embajadores", "cotos").map(::stop)

    @Test
    fun `an alert is active from its start until just before its end`() {
        val alert = alert(periods = listOf(AlertPeriod(now, now + 1.hours)))

        assertFalse(alert.isActiveAt(now - 1.seconds))
        assertTrue(alert.isActiveAt(now))
        assertTrue(alert.isActiveAt(now + 1.hours - 1.seconds))
        assertFalse(alert.isActiveAt(now + 1.hours))
    }

    @Test
    fun `a period can have no start or no end, and an alert can have several or none`() {
        assertTrue(alert(periods = listOf(AlertPeriod(null, now + 1.hours))).isActiveAt(now))
        assertTrue(alert(periods = listOf(AlertPeriod(now, null))).isActiveAt(now + 9000.hours))
        assertTrue(alert(periods = emptyList()).isActiveAt(now))
        val twoNights = alert(
            periods = listOf(
                AlertPeriod(now - 25.hours, now - 24.hours),
                AlertPeriod(now - 1.hours, now + 1.hours),
            ),
        )
        assertTrue(twoNights.isActiveAt(now))
        assertFalse(twoNights.isActiveAt(now - 12.hours))
    }

    @Test
    fun `an alert of several lines is about all their routes, also those that it does not name`() {
        val match = match(AlertTarget(routeId = "5a"), AlertTarget(routeId = "9"))

        assertEquals(listOf("5a", "5b", "9"), match.routes.map { it.id })
        assertTrue(match.isAbout(routeRef("5b")))
        assertTrue(match.isAbout(routeRef("9")))
        assertFalse(match.isAbout(routeRef("x")))
        // Its stops are not affected on their own, but its trains there are.
        assertFalse(match.isAbout(stopRef("atocha")))
        assertTrue(match.isAbout(routeRef("9"), stopRef("atocha")))
    }

    @Test
    fun `an alert of the C5 of a city is not about that of another one`() {
        val c5s = listOf("10T1C5", "10T2C5", "40T1C5").map { route(it, "C5") }

        val match = listOf(alert(targets = listOf(AlertTarget("10T1C5")))).matchedWith(c5s, stops, now).single()

        assertEquals(listOf("10T1C5", "10T2C5"), match.routes.map { it.id })
    }

    @Test
    fun `two lines without a name are not the same line`() {
        val unnamed = listOf(route("x", null), route("y", null))

        val match = listOf(alert(targets = listOf(AlertTarget("x")))).matchedWith(unnamed, stops, now).single()

        assertEquals(listOf("x"), match.routes.map { it.id })
    }

    @Test
    fun `the lift of a station matters only to who gets on or off there`() {
        val match = match(AlertTarget(stopId = "atocha"))

        assertTrue(match.isAbout(stopRef("atocha")))
        assertFalse(match.isAbout(routeRef("5a")))
        assertFalse(match.isAbout(routeRef("5a"), stopRef("atocha")))
        assertTrue(match.isAboutRide(routeRef("5a"), listOf("atocha", "embajadores", "cotos")))
        assertTrue(match.isAboutRide(routeRef("5a"), listOf("embajadores", "atocha")))
        assertFalse(match.isAboutRide(routeRef("5a"), listOf("embajadores", "atocha", "cotos")))
    }

    @Test
    fun `an alert of a line at a stop is only about both`() {
        val match = match(AlertTarget("5a", "atocha"))

        assertTrue(match.isAbout(routeRef("5b"), stopRef("atocha")))
        assertFalse(match.isAbout(routeRef("9"), stopRef("atocha")))
        assertFalse(match.isAbout(routeRef("5b"), stopRef("cotos")))
        assertTrue(match.isAbout(routeRef("5b")))
        assertTrue(match.isAboutRide(routeRef("5b"), listOf("cotos", "atocha", "embajadores")))
        assertFalse(match.isAboutRide(routeRef("9"), listOf("cotos", "atocha", "embajadores")))
        assertFalse(match.isAboutRide(routeRef("5b"), listOf("cotos", "embajadores")))
    }

    @Test
    fun `an alert of the whole network is about every line`() {
        val match = match(AlertTarget())

        assertTrue(match.isAboutEverything)
        assertTrue(match.isAbout(routeRef("9")))
        assertTrue(match.isAbout(routeRef("9"), stopRef("cotos")))
        assertTrue(match.isAboutRide(routeRef("9"), listOf("cotos", "atocha")))
        assertFalse(match.isAbout(stopRef("cotos")))
    }

    @Test
    fun `the same id in another mode is something else`() {
        val match = match(AlertTarget(routeId = "9"), AlertTarget(stopId = "atocha"))

        assertFalse(match.isAbout(RouteRef(TransportMode.METRO, "9")))
        assertFalse(match.isAbout(StopRef(TransportMode.METRO, "atocha")))
        assertFalse(match.isAboutRide(RouteRef(TransportMode.METRO, "9"), listOf("atocha", "cotos")))
    }

    @Test
    fun `what is not in the timetable or not active is left out, and the newest go first`() {
        val alerts = listOf(
            alert("valencia", targets = listOf(AlertTarget("40T1"), AlertTarget(stopId = "65000"))),
            alert("valencia at atocha", targets = listOf(AlertTarget("40T1", "atocha"))),
            alert("nothing", targets = emptyList()),
            alert("no date", targets = listOf(AlertTarget("9"))),
            alert("old", listOf(AlertPeriod(now - 9.hours, null)), listOf(AlertTarget("9"))),
            alert("finished", listOf(AlertPeriod(null, now)), listOf(AlertTarget("9"))),
            alert("new", listOf(AlertPeriod(now - 1.hours, null)), listOf(AlertTarget("5a"), AlertTarget("40T1"))),
            alert("lift", listOf(AlertPeriod(now - 0.5.hours, null)), listOf(AlertTarget(stopId = "atocha"))),
        )

        val ids = alerts.matchedWith(routes, stops, now).map { it.alert.id }
        assertEquals(listOf("lift", "new", "old", "no date"), ids)
    }

    @Test
    fun `a text is in the language of the user if it can be`() {
        val text = AlertText(mapOf("es" to "Huelga", "en" to "Strike"))

        assertEquals("Strike", text.inLanguage("en"))
        assertEquals("Huelga", text.inLanguage("fr"))
        assertEquals("Obras", AlertText("Obras").inLanguage("en"))
        assertEquals("Grève", AlertText(mapOf("fr" to "Grève")).inLanguage("en"))
    }

    private fun match(vararg targets: AlertTarget) =
        listOf(alert(targets = targets.toList())).matchedWith(routes, stops, now).single()

    private fun alert(
        id: String = "alert",
        periods: List<AlertPeriod> = emptyList(),
        targets: List<AlertTarget> = emptyList(),
    ) = ServiceAlert(
        mode = TransportMode.CERCANIAS,
        id = id,
        cause = AlertCause.UNKNOWN,
        effect = AlertEffect.UNKNOWN,
        periods = periods,
        targets = targets,
        title = null,
        description = AlertText(id),
        url = null,
    )

    private fun routeRef(id: String) = RouteRef(TransportMode.CERCANIAS, id)

    private fun stopRef(id: String) = StopRef(TransportMode.CERCANIAS, id)

    private fun route(id: String, name: String?) =
        Route(TransportMode.CERCANIAS, id, name, longName = null, colour = null, textColour = null)

    private fun stop(id: String) = Stop(
        mode = TransportMode.CERCANIAS,
        id = id,
        code = null,
        name = id,
        description = null,
        latitude = 40.4,
        longitude = -3.7,
        isWheelchairAccessible = null,
    )
}
