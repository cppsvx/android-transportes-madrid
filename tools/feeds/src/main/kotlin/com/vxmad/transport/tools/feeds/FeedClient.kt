package com.vxmad.transport.tools.feeds

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** A feed or a licence that cannot be used, with the reason to show in the report. */
class FeedException(message: String) : Exception(message)

/** What a server answered. [body] is a temporary file that [FeedClient] deletes when it closes. */
class Download(val status: Int, val contentType: String, val lastModified: String?, val body: Path) {
    fun text(): String = Files.readString(body)
}

/** Downloads to temporary files, because the largest feeds do not fit comfortably in memory. */
class FeedClient : AutoCloseable {
    private val directory = Files.createTempDirectory("feeds")
    private val client = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    fun get(url: String): Download = send(request(url).GET().build())

    fun postSoap(url: String, action: String, envelope: String): Download =
        send(
            request(url)
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPAction", "\"$action\"")
                .POST(HttpRequest.BodyPublishers.ofString(envelope))
                .build(),
        )

    private fun request(url: String) = HttpRequest.newBuilder(URI(url)).header("User-Agent", USER_AGENT)

    private fun send(request: HttpRequest): Download {
        val file = Files.createTempFile(directory, "download", null)
        // The timeout of HttpRequest does not cover the body, so the whole exchange is limited here.
        val response = client.sendAsync(request, HttpResponse.BodyHandlers.ofFile(file))
            .get(TIMEOUT_MINUTES, TimeUnit.MINUTES)
        if (response.statusCode() != HTTP_OK) {
            throw FeedException("HTTP ${response.statusCode()} from ${request.uri()}")
        }
        return Download(
            status = response.statusCode(),
            contentType = response.headers().firstValue("Content-Type").orElse("no content type"),
            lastModified = response.headers().firstValue("Last-Modified").orElse(null),
            body = file,
        )
    }

    override fun close() {
        directory.toFile().deleteRecursively()
    }

    private companion object {
        const val USER_AGENT = "feed-verifier/1.0"
        const val HTTP_OK = 200
        const val TIMEOUT_MINUTES = 10L
    }
}
