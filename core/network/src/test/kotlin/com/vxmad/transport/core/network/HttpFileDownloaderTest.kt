package com.vxmad.transport.core.network

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CancellationException

class HttpFileDownloaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val url get() = "http://${server.address.hostString}:${server.address.port}/feed.zip"
    private val target by lazy { folder.root.resolve("feed.zip") }
    private val content = ByteArray(200_000) { it.toByte() }
    private val version = FileVersion(etag = "\"v1\"", lastModified = "Wed, 23 Dec 2026 03:09:08 GMT")

    @Before
    fun startServer() = server.start()

    @After
    fun stopServer() = server.stop(0)

    @Test
    fun `saves the file and returns its version`() {
        serve { it.sendFile() }

        assertEquals(version, HttpFileDownloader().download(url, target, known = null) {})
        assertEquals(content.toList(), target.readBytes().toList())
    }

    @Test
    fun `does not download a version that it already has`() {
        serve {
            if (it.requestHeaders.getFirst("If-None-Match") == version.etag) {
                it.sendResponseHeaders(304, -1)
            } else {
                it.sendFile()
            }
        }

        assertNull(HttpFileDownloader().download(url, target, known = version) {})
        assertFalse(target.exists())
    }

    @Test
    fun `an error of the server is a failure`() {
        serve { it.sendResponseHeaders(403, -1) }

        val error = assertThrows(IOException::class.java) {
            HttpFileDownloader().download(url, target, known = null) {}
        }
        assertEquals("HTTP 403 from $url", error.message)
    }

    @Test
    fun `a file that is cut off is a failure`() {
        serve {
            it.sendResponseHeaders(200, content.size.toLong())
            it.responseBody.write(content, 0, 1000)
            it.responseBody.flush()
            server.stop(0)
        }

        assertThrows(IOException::class.java) { HttpFileDownloader().download(url, target, known = null) {} }
    }

    @Test
    fun `the caller can cancel it`() {
        serve { it.sendFile() }

        assertThrows(CancellationException::class.java) {
            HttpFileDownloader().download(url, target, known = null) { throw CancellationException() }
        }
    }

    private fun serve(answer: (HttpExchange) -> Unit) {
        server.createContext("/feed.zip") { exchange -> exchange.use(answer) }
    }

    private fun HttpExchange.sendFile() {
        responseHeaders.add("ETag", version.etag)
        responseHeaders.add("Last-Modified", version.lastModified)
        sendResponseHeaders(200, content.size.toLong())
        responseBody.write(content)
    }

    private fun HttpExchange.use(answer: (HttpExchange) -> Unit) = try {
        answer(this)
    } finally {
        close()
    }
}
