package com.vxmad.transport.server.emtproxy

import com.vxmad.transport.core.network.emt.EmtArrival
import com.vxmad.transport.core.network.emt.EmtArrivals
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val CODE_OK = "00"
private val timeout: Duration = Duration.ofSeconds(8)

/** After a login that fails, the next one waits, so that EMT does not block the account. */
private val loginPause = 1.minutes

/** EMT gives 999999 seconds to a bus that is far away. */
private val maxWait = 2.hours

private const val ARRIVALS_REQUEST =
    """{"cultureInfo":"ES","Text_StopRequired_YN":"N","Text_EstimationsRequired_YN":"Y","Text_IncidencesRequired_YN":"N"}"""

private val json = Json { ignoreUnknownKeys = true }

/** The daily calls have run out. */
internal class LimitReachedException(message: String) : IOException(message)

/**
 * The bus API of EMT (https://apidocs.emtmadrid.es). Its functions block, and can be called from
 * several threads. The messages of its exceptions have neither the key nor the stop, because they
 * are logged.
 */
internal class EmtApi(
    private val url: String,
    private val credentials: Map<String, String>,
    private val budget: DailyBudget,
    private val clock: Clock,
) {
    private val client = HttpClient.newBuilder().connectTimeout(timeout).build()
    private var token: String? = null
    private var lastFailedLogin = Instant.DISTANT_PAST

    /** The next buses at a stop. Throws an [IOException] if EMT does not give them. */
    fun arrivals(stopId: String): EmtArrivals {
        val firstToken = tokenOtherThan(null)
        val answer = requestArrivals(stopId, firstToken)
            // The token expired, so once more with a new one.
            ?: requestArrivals(stopId, tokenOtherThan(firstToken))
            ?: throw IOException("EMT rejects a new token")
        val now = clock.now()
        return EmtArrivals(
            updatedAt = now,
            arrivals = answer.flatMap { it.arrivals }.mapNotNull { it.toArrival(now) }.sortedBy { it.time },
            attribution = "Powered by EMT de Madrid",
            attributionUrl = "https://www.emtmadrid.es",
        )
    }

    /** Null if the token is not valid. */
    private fun requestArrivals(stopId: String, token: String): List<StopData>? {
        val request = HttpRequest.newBuilder(URI("$url/v2/transport/busemtmad/stops/$stopId/arrives/"))
            .header("accessToken", token)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(ARRIVALS_REQUEST))
        val response = send(request)
        if (response.statusCode() == HttpURLConnection.HTTP_UNAUTHORIZED) return null
        return response.read()
    }

    /** Several requests can find at once that the [expired] token is not valid. Only the first one logs in. */
    @Synchronized
    private fun tokenOtherThan(expired: String?): String {
        token?.let { if (it != expired) return it }
        if (clock.now() - lastFailedLogin < loginPause) throw IOException("The last login failed")
        return try {
            login().also { token = it }
        } catch (e: IOException) {
            lastFailedLogin = clock.now()
            throw e
        }
    }

    private fun login(): String {
        val request = HttpRequest.newBuilder(URI("$url/v2/mobilitylabs/user/login/"))
        credentials.forEach { (name, value) -> request.header(name, value) }
        // The documentation gives 00, and 01 is a token that was already there.
        val sessions = send(request).read<Session>(codes = setOf(CODE_OK, "01"))
        return sessions.firstOrNull()?.accessToken ?: throw IOException("EMT gives no token")
    }

    private fun send(request: HttpRequest.Builder): HttpResponse<String> {
        budget.spend()
        return client.send(request.timeout(timeout).build(), HttpResponse.BodyHandlers.ofString())
    }

    private inline fun <reified T> HttpResponse<String>.read(codes: Set<String> = setOf(CODE_OK)): List<T> = try {
        val answer = json.decodeFromString<Answer>(body())
        if (answer.code !in codes) throw IOException("EMT answers HTTP ${statusCode()} with the code ${answer.code}")
        json.decodeFromJsonElement<List<T>>(answer.data)
    } catch (e: SerializationException) {
        // Without the cause, because its message has a part of the answer.
        throw IOException("EMT answers HTTP ${statusCode()} with unexpected content: ${e::class.simpleName}")
    }

    private fun BusData.toArrival(now: Instant): EmtArrival? {
        val wait = estimateArrive.content.toLongOrNull()?.seconds
        return wait?.takeIf { it in 0.seconds..maxWait }?.let { EmtArrival(line.content.trim(), destination, now + it) }
    }
}

@Serializable
private class Answer(val code: String, val data: JsonElement)

@Serializable
private class Session(val accessToken: String)

@Serializable
private class StopData(@SerialName("Arrive") val arrivals: List<BusData> = emptyList())

/** The documentation does not agree on which values are numbers and which are texts. */
@Serializable
private class BusData(val line: JsonPrimitive, val destination: String = "", val estimateArrive: JsonPrimitive)
