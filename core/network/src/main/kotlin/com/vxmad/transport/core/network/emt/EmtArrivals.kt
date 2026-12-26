package com.vxmad.transport.core.network.emt

import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.decode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import kotlin.time.Instant

/** What :server:emt-proxy answers: the next buses at a stop. */
@Serializable
data class EmtArrivals(
    /** When EMT was asked. The proxy gives the same answer for some seconds. */
    val updatedAt: Instant,
    /** Only the next ones of each line, and none that is far away. */
    val arrivals: List<EmtArrival>,
    val attribution: String,
    val attributionUrl: String,
) {
    fun encode(): String = Json.encodeToString(serializer(), this)
}

/** EMT does not say which trip of the timetable it is. */
@Serializable
data class EmtArrival(
    /** The name of the line, as in the timetable. `1` and `001` are different lines. */
    val line: String,
    val destination: String,
    val time: Instant,
)

/** Reads the real time of EMT from the proxy at [baseUrl], which has the key (docs/DECISIONS.md, D14). */
class EmtProxyClient(private val fetcher: TextFetcher, private val baseUrl: String) {
    /** It blocks. */
    @Throws(IOException::class)
    fun arrivals(stopId: String): EmtArrivals =
        fetcher.decode("$baseUrl/v1/stops/$stopId/arrivals", EmtArrivals.serializer())
}
