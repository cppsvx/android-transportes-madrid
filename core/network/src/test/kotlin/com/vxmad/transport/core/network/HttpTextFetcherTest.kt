package com.vxmad.transport.core.network

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress

class HttpTextFetcherTest {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val url get() = "http://${server.address.hostString}:${server.address.port}/feed.json"

    @Before
    fun startServer() = server.start()

    @After
    fun stopServer() = server.stop(0)

    @Test
    fun `reads the text, and does not say which phone it is`() {
        var userAgent: String? = null
        val text = """{"name":"Chamartín"}"""
        server.createContext("/feed.json") {
            userAgent = it.requestHeaders.getFirst("User-Agent")
            val bytes = text.toByteArray()
            it.sendResponseHeaders(200, bytes.size.toLong())
            it.responseBody.write(bytes)
            it.close()
        }

        assertEquals(text, HttpTextFetcher().fetch(url))
        assertEquals("transit-app/1.0", userAgent)
    }

    @Test
    fun `an error of the server is a failure`() {
        server.createContext("/feed.json") {
            it.sendResponseHeaders(503, -1)
            it.close()
        }

        val error = assertThrows(IOException::class.java) { HttpTextFetcher().fetch(url) }
        assertEquals("HTTP 503 from $url", error.message)
    }
}
