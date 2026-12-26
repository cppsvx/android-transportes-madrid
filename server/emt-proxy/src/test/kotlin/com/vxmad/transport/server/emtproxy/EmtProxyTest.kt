package com.vxmad.transport.server.emtproxy

import com.sun.net.httpserver.HttpServer
import com.vxmad.transport.core.network.HttpTextFetcher
import com.vxmad.transport.core.network.emt.EmtProxyClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URI
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val PASS_KEY = "the-secret-key"

/** The whole proxy, over HTTP, with a fake EMT that answers like the real one. */
class EmtProxyTest {
    private class TestClock(@Volatile var now: Instant = Instant.parse("2026-12-24T11:00:00Z")) : Clock {
        override fun now() = now
    }

    private val clock = TestClock()
    private val loginCount = AtomicInteger()
    private val arrivalsCount = AtomicInteger()

    @Volatile
    private var isEmtWorking = true
    private val emt = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private lateinit var proxy: EmtProxy

    @Before
    fun startServers() {
        emt.executor = Executors.newCachedThreadPool()
        emt.answer("/v2/mobilitylabs/user/login/") { headers ->
            if (headers["passKey"] == PASS_KEY && headers["X-ClientId"] == "client") {
                200 to """{"code":"00","data":[{"accessToken":"token-${loginCount.incrementAndGet()}"}]}"""
            } else {
                405 to """{"code":"84","description":"","data":[]}"""
            }
        }
        emt.answer("/v2/transport/busemtmad/stops/72/arrives/") { headers ->
            arrivalsCount.incrementAndGet()
            when {
                !isEmtWorking -> 500 to "<html>"
                headers["accessToken"] != "token-$loginCount" -> 401 to """{"code":"80","data":[]}"""
                else -> 200 to ARRIVALS
            }
        }
        emt.start()
        start()
    }

    @After
    fun stopServers() {
        proxy.close()
        emt.stop(0)
    }

    @Test
    fun `the app gets the buses of a stop, without those that are far away`() {
        val answer = EmtProxyClient(HttpTextFetcher(), "http://localhost:${proxy.port}").arrivals("72")

        assertEquals(
            listOf(Triple("45", "REINA VICTORIA", 71.seconds), Triple("001", "ATOCHA", 5.minutes)),
            answer.arrivals.map { Triple(it.line, it.destination, it.time - clock.now) },
        )
        assertEquals("Powered by EMT de Madrid", answer.attribution)
        assertEquals(clock.now, answer.updatedAt)
    }

    @Test
    fun `repeated requests use the cache for 15 seconds, with one login`() {
        val first = get("/v1/stops/72/arrivals")
        clock.now += 14.seconds
        assertEquals(first, get("/v1/stops/72/arrivals"))
        assertEquals(first, get("/v1/stops/0072/arrivals"))
        assertEquals(1, arrivalsCount.get())

        clock.now += 1.seconds
        get("/v1/stops/72/arrivals")
        assertEquals(2, arrivalsCount.get())
        assertEquals(1, loginCount.get())
    }

    @Test
    fun `simultaneous requests share one call`() {
        val threads = Executors.newFixedThreadPool(10)
        val answers = threads.invokeAll(List(10) { java.util.concurrent.Callable { get("/v1/stops/72/arrivals") } })

        assertEquals(1, answers.map { it.get() }.distinct().size)
        assertEquals(1, arrivalsCount.get())
        threads.shutdown()
    }

    @Test
    fun `an expired token is replaced`() {
        get("/v1/stops/72/arrivals")
        // EMT now accepts only another token.
        loginCount.incrementAndGet()
        clock.now += 1.minutes

        assertEquals(200, get("/v1/stops/72/arrivals").first)
        assertEquals(3, loginCount.get())
    }

    @Test
    fun `a failure of EMT has no details, and is not repeated for 5 seconds`() {
        isEmtWorking = false
        assertEquals(502 to "{}", get("/v1/stops/72/arrivals"))
        assertEquals(502 to "{}", get("/v1/stops/72/arrivals"))
        assertEquals(1, arrivalsCount.get())

        isEmtWorking = true
        clock.now += 5.seconds
        assertEquals(200, get("/v1/stops/72/arrivals").first)
    }

    @Test
    fun `a caller with too many requests has to wait for the next minute`() {
        start(requestsPerMinute = 3)
        assertEquals(listOf(200, 200, 200, 429), List(4) { get("/v1/stops/72/arrivals").first })
        assertEquals(200, get("/health").first)

        clock.now += 1.minutes
        assertEquals(200, get("/v1/stops/72/arrivals").first)
    }

    @Test
    fun `behind a platform, the caller is the last address of the header`() {
        start(requestsPerMinute = 1, "CLIENT_ADDRESS_HEADER" to "X-Forwarded-For")

        assertEquals(200, get("/v1/stops/72/arrivals", forwardedFor = "10.0.0.1").first)
        assertEquals(200, get("/v1/stops/72/arrivals", forwardedFor = "10.0.0.2").first)
        // The first address is what the caller wrote to look like another one.
        assertEquals(429, get("/v1/stops/72/arrivals", forwardedFor = "9.9.9.9, 10.0.0.1").first)
    }

    @Test
    fun `after the calls of the day it stops asking EMT until the next one`() {
        // One is for the login.
        start(requestsPerMinute = 60, "EMT_DAILY_LIMIT" to "2")
        assertEquals(200, get("/v1/stops/72/arrivals").first)
        clock.now += 1.minutes
        assertEquals(503, get("/v1/stops/72/arrivals").first)
        assertEquals(1, arrivalsCount.get())

        clock.now = Instant.parse("2026-12-24T23:00:00Z")
        assertEquals(200, get("/v1/stops/72/arrivals").first)
    }

    @Test
    fun `it answers only what the app needs`() {
        assertEquals(404, get("/").first)
        assertEquals(404, get("/v1/stops/72").first)
        assertEquals(404, get("/v1/stops/..%2f..%2fuser/arrivals").first)
        assertEquals(404, get("/v1/stops/123456/arrivals").first)
        assertEquals(405, get("/v1/stops/72/arrivals", method = "POST").first)
        assertEquals(0, arrivalsCount.get())
    }

    @Test
    fun `a wrong key does not log in again at once, and is never shown`() {
        start(requestsPerMinute = 60, "EMT_PASS_KEY" to "wrong-key")

        val answer = get("/v1/stops/72/arrivals")

        assertEquals(502 to "{}", answer)
        assertEquals(502, get("/v1/stops/73/arrivals").first)
        assertEquals(0, arrivalsCount.get())
    }

    @Test
    fun `it does not start without a key, and does not say the one it has`() {
        assertThrows(IllegalArgumentException::class.java) { Configuration(mapOf("EMT_CLIENT_ID" to "client")) }
        val configuration = Configuration(mapOf("EMT_CLIENT_ID" to "client", "EMT_PASS_KEY" to PASS_KEY))
        assertFalse(PASS_KEY in configuration.toString())
    }

    private fun start(requestsPerMinute: Int = 60, vararg settings: Pair<String, String>) {
        if (::proxy.isInitialized) proxy.close()
        val environment = mapOf(
            "PORT" to ServerSocket(0).use { it.localPort }.toString(),
            "EMT_URL" to "http://${emt.address.hostString}:${emt.address.port}",
            "EMT_CLIENT_ID" to "client",
            "EMT_PASS_KEY" to PASS_KEY,
        ) + settings
        proxy = createProxy(Configuration(environment), clock, requestsPerMinute)
        proxy.start()
    }

    private fun get(path: String, method: String = "GET", forwardedFor: String? = null): Pair<Int, String> {
        val connection = URI("http://localhost:${proxy.port}$path").toURL().openConnection() as HttpURLConnection
        connection.requestMethod = method
        forwardedFor?.let { connection.setRequestProperty("X-Forwarded-For", it) }
        val status = connection.responseCode
        val body = if (status < 400) connection.inputStream else connection.errorStream
        return status to body.use { it.readBytes().decodeToString() }
    }

    /** [answer] gives the status and the body from the headers of the request. */
    private fun HttpServer.answer(path: String, answer: (Headers) -> Pair<Int, String>) = createContext(path) {
        val (status, body) = answer(Headers(it.requestHeaders))
        val bytes = body.toByteArray()
        it.sendResponseHeaders(status, bytes.size.toLong())
        it.responseBody.write(bytes)
        it.close()
    }

    private class Headers(private val headers: com.sun.net.httpserver.Headers) {
        operator fun get(name: String): String? = headers.getFirst(name)
    }

    private companion object {
        /** From the documentation of EMT, with some values as texts and a bus that is far away. */
        val ARRIVALS = """
            {"code": "00", "description": "Data recovered  OK, (lapsed: 91 millsecs)", "data": [{"Arrive": [
            {"line": "001", "stop": "72", "isHead": "False", "destination": "ATOCHA", "deviation": 0, "bus": 1,
             "geometry": {"type": "Point", "coordinates": [-3.69, 40.41]}, "estimateArrive": "300", "DistanceBus": 900},
            {"line": "45", "stop": "72", "isHead": "False", "destination": "REINA VICTORIA", "bus": 6746,
             "estimateArrive": 71, "DistanceBus": 363, "positionTypeBus": "0"},
            {"line": "45", "stop": "72", "destination": "REINA VICTORIA", "bus": 2, "estimateArrive": 999999}
            ], "StopInfo": [], "ExtraInfo": [], "Incident": {}}]}
        """.trimIndent()
    }
}
