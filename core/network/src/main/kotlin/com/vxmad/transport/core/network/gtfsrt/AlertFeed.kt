package com.vxmad.transport.core.network.gtfsrt

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.ServiceAlert
import java.io.IOException
import kotlin.time.Instant

private const val RENFE_ALERTS = "https://gtfsrt.renfe.com/alerts.json"

data class AlertFeed(
    /** When the operator created it. */
    val timestamp: Instant,
    val alerts: List<ServiceAlert>,
)

/** The service alerts of an operator. */
fun interface AlertSource {
    /** It blocks. */
    @Throws(IOException::class)
    fun load(): AlertFeed
}

/**
 * Alerts of Cercanías, for the whole country. Renfe gives only a text, without a title, a cause or an
 * effect, and the end of an alert is that it leaves the feed.
 */
class RenfeAlerts(private val client: GtfsRtClient) : AlertSource {
    override fun load(): AlertFeed = client.alerts(RENFE_ALERTS, TransportMode.CERCANIAS)
}
