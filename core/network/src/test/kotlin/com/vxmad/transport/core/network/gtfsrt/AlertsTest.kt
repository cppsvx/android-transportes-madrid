package com.vxmad.transport.core.network.gtfsrt

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertCause
import com.vxmad.transport.core.common.alerts.AlertEffect
import com.vxmad.transport.core.common.alerts.AlertPeriod
import com.vxmad.transport.core.common.alerts.AlertTarget
import com.vxmad.transport.core.common.alerts.AlertText
import com.vxmad.transport.core.common.alerts.ServiceAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import kotlin.time.Instant

class AlertsTest {
    private val feed = read(checkNotNull(javaClass.getResource("/gtfsrt/alerts.json")).readText())

    @Test
    fun `reads an alert of Renfe, of several lines and without a cause, an effect or an end`() {
        assertEquals(Instant.parse("2026-12-27T12:00:00Z"), feed.timestamp)
        assertEquals(
            ServiceAlert(
                mode = TransportMode.CERCANIAS,
                id = "AVISO_535004",
                cause = AlertCause.UNKNOWN,
                effect = AlertEffect.UNKNOWN,
                periods = listOf(AlertPeriod(Instant.parse("2026-12-27T09:16:00Z"), end = null)),
                targets = listOf("10T0017C5", "10T0018C5", "10T0001C9").map { AlertTarget(routeId = it) },
                title = null,
                description = AlertText(
                    mapOf("es" to "#MadC5 #MadC9 Debido a una incidencia,\nlos trenes circulan con demoras."),
                ),
                url = null,
            ),
            feed.alerts.first(),
        )
    }

    @Test
    fun `of two texts in the same language it is the first one, and an end of 0 is none`() {
        val lift = alert("AVISO_512288")

        assertEquals(AlertText(mapOf("es" to "Ascensor fuera de servicio.")), lift.description)
        assertEquals(null, lift.periods.single().end)
        assertEquals(listOf(AlertTarget(stopId = "10200")), lift.targets)
    }

    @Test
    fun `reads the cause, the effect, the languages and several periods`() {
        val strike = alert("strike")

        assertEquals(AlertCause.STRIKE, strike.cause)
        assertEquals(AlertEffect.REDUCED_SERVICE, strike.effect)
        assertEquals(AlertText(mapOf("es" to "Huelga", "en" to "Strike")), strike.title)
        assertEquals(AlertText("https://example.com/huelga"), strike.url)
        assertEquals(
            listOf(
                AlertPeriod(Instant.parse("2026-12-28T00:00:00Z"), Instant.parse("2026-12-28T04:00:00Z")),
                AlertPeriod(Instant.parse("2026-12-29T00:00:00Z"), Instant.parse("2026-12-29T04:00:00Z")),
            ),
            strike.periods,
        )
        // Only the agency: it is the whole network.
        assertEquals(listOf(AlertTarget()), strike.targets)
    }

    @Test
    fun `a problem of one train is not one of its line`() {
        val alert = alert("one train")

        assertEquals(listOf(AlertTarget("10T0018C5", "18000")), alert.targets)
        assertEquals(AlertCause.OTHER, alert.cause)
        assertEquals(AlertEffect.NO_EFFECT, alert.effect)
    }

    @Test
    fun `a code that does not exist yet is unknown`() {
        assertEquals(AlertCause.UNKNOWN, alert("new codes").cause)
        assertEquals(AlertEffect.UNKNOWN, alert("new codes").effect)
    }

    @Test
    fun `knows all the codes of the standard`() {
        val causes = "UNKNOWN_CAUSE OTHER_CAUSE TECHNICAL_PROBLEM STRIKE DEMONSTRATION ACCIDENT HOLIDAY WEATHER " +
            "MAINTENANCE CONSTRUCTION POLICE_ACTIVITY MEDICAL_EMERGENCY"
        val effects = "UNKNOWN_EFFECT OTHER_EFFECT NO_SERVICE REDUCED_SERVICE SIGNIFICANT_DELAYS DETOUR " +
            "ADDITIONAL_SERVICE MODIFIED_SERVICE STOP_MOVED NO_EFFECT ACCESSIBILITY_ISSUE"

        assertEquals(AlertCause.entries, causes.split(' ').map { withCodes(cause = it).cause })
        assertEquals(AlertEffect.entries, effects.split(' ').map { withCodes(effect = it).effect })
    }

    @Test
    fun `leaves out what has no text, is deleted or is not an alert`() {
        assertEquals(
            listOf("AVISO_535004", "AVISO_512288", "strike", "one train", "new codes"),
            feed.alerts.map { it.id },
        )
    }

    @Test
    fun `other content is a failure of the connection`() {
        listOf("", "<html>En mantenimiento</html>", "{}").forEach {
            assertThrows(it, IOException::class.java) { read(it) }
        }
    }

    @Test
    fun `reads the feed of Cercanías`() {
        val urls = mutableListOf<String>()
        val client = GtfsRtClient { url ->
            urls += url
            """{"header":{"timestamp":"1798372800"}}"""
        }

        assertEquals(emptyList<ServiceAlert>(), RenfeAlerts(client).load().alerts)
        assertEquals(listOf("https://gtfsrt.renfe.com/alerts.json"), urls)
    }

    private fun alert(id: String) = feed.alerts.single { it.id == id }

    private fun withCodes(cause: String = "STRIKE", effect: String = "DETOUR") = read(
        """
        {"header":{"timestamp":"1798372800"},"entity":[{"id":"1","alert":{"cause":"$cause","effect":"$effect",
        "headerText":{"translation":[{"text":"Aviso"}]}}}]}
        """,
    ).alerts.single()

    private fun read(text: String) =
        GtfsRtClient { text }.alerts("https://example.com", TransportMode.CERCANIAS)
}
