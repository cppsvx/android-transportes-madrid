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

class HttpSoapSenderTest {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val url get() = "http://${server.address.hostString}:${server.address.port}/service"

    @Before
    fun startServer() = server.start()

    @After
    fun stopServer() = server.stop(0)

    @Test
    fun `sends the envelope and the action, and gives the answer`() {
        val received = mutableListOf<String?>()
        server.createContext("/service") {
            received += listOf(
                it.requestMethod,
                it.requestHeaders.getFirst("SOAPAction"),
                it.requestHeaders.getFirst("User-Agent"),
                it.requestBody.readBytes().decodeToString(),
            )
            val answer = "<ñ/>".toByteArray()
            it.sendResponseHeaders(200, answer.size.toLong())
            it.responseBody.write(answer)
            it.close()
        }

        assertEquals("<ñ/>", HttpSoapSender().send(url, "list", "<año/>"))
        assertEquals(listOf("POST", "\"list\"", "transit-app/1.0", "<año/>"), received)
    }

    @Test
    fun `a refusal is a failure`() {
        server.createContext("/service") {
            it.sendResponseHeaders(403, -1)
            it.close()
        }

        val error = assertThrows(IOException::class.java) { HttpSoapSender().send(url, "list", "<a/>") }
        assertEquals("HTTP 403 from $url", error.message)
    }
}
