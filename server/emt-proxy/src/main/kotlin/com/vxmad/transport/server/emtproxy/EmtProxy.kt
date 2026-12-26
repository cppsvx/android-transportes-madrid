package com.vxmad.transport.server.emtproxy

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.vxmad.transport.core.network.emt.EmtArrivals
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val HTTP_TOO_MANY_REQUESTS = 429
private const val THREAD_COUNT = 32
private val arrivalsPath = Regex("/v1/stops/(\\d{1,5})/arrivals")

/**
 * Answers `GET /v1/stops/{number}/arrivals` with an [EmtArrivals], and `GET /health`.
 *
 * It logs only the problems of EMT, never who asks nor for which stop.
 */
internal class EmtProxy(
    port: Int,
    private val rateLimiter: RateLimiter,
    private val clientAddressHeader: String?,
    private val arrivals: (stopId: String) -> EmtArrivals,
) : AutoCloseable {
    private val threads: ExecutorService = Executors.newFixedThreadPool(THREAD_COUNT)
    private val server = HttpServer.create(InetSocketAddress(port), 0)

    val port: Int get() = server.address.port

    fun start() {
        server.executor = threads
        server.createContext("/") { exchange -> exchange.use { it.send(answer(it)) } }
        server.start()
    }

    override fun close() {
        server.stop(0)
        threads.shutdown()
    }

    private fun answer(exchange: HttpExchange): Answer {
        val path = exchange.requestURI.path
        val stopId = arrivalsPath.matchEntire(path)?.groupValues?.get(1)
        return when {
            exchange.requestMethod != "GET" -> Answer(HttpURLConnection.HTTP_BAD_METHOD)

            path == "/health" -> Answer(HttpURLConnection.HTTP_OK, """{"status":"ok"}""")

            stopId == null -> Answer(HttpURLConnection.HTTP_NOT_FOUND)

            !rateLimiter.accept(exchange.caller()) -> Answer(HTTP_TOO_MANY_REQUESTS)

            // Without zeros at the start, so that a stop has only one name.
            else -> findArrivals(stopId.toInt().toString())
        }
    }

    private fun findArrivals(stopId: String): Answer = try {
        Answer(HttpURLConnection.HTTP_OK, arrivals(stopId).encode())
    } catch (e: LimitReachedException) {
        System.err.println(e.message)
        Answer(HttpURLConnection.HTTP_UNAVAILABLE)
    } catch (e: IOException) {
        System.err.println("No arrivals: $e")
        Answer(HttpURLConnection.HTTP_BAD_GATEWAY)
    }

    /** The platform adds the address at the end: what comes before can be written by the caller. */
    private fun HttpExchange.caller(): String =
        clientAddressHeader?.let { requestHeaders[it]?.lastOrNull() }?.substringAfterLast(',')?.trim()
            ?: remoteAddress.address.hostAddress

    private class Answer(val status: Int, val body: String = "{}")

    private fun HttpExchange.send(answer: Answer) {
        val bytes = answer.body.toByteArray()
        responseHeaders["Content-Type"] = "application/json; charset=utf-8"
        if (answer.status == HTTP_TOO_MANY_REQUESTS) responseHeaders["Retry-After"] = "60"
        sendResponseHeaders(answer.status, bytes.size.toLong())
        responseBody.write(bytes)
    }
}

/** An [HttpExchange] is closed even if the answer fails. */
private inline fun HttpExchange.use(action: (HttpExchange) -> Unit) = try {
    action(this)
} finally {
    close()
}
