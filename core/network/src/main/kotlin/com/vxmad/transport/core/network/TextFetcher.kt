package com.vxmad.transport.core.network

import java.io.IOException
import java.net.HttpURLConnection

/** Shorter than for the large files: the user is waiting. */
private const val TIMEOUT_MILLIS = 10_000

/** Reads small documents, such as the JSON of a real-time feed. */
fun interface TextFetcher {
    /** It blocks. */
    @Throws(IOException::class)
    fun fetch(url: String): String
}

class HttpTextFetcher : TextFetcher {
    override fun fetch(url: String): String {
        val connection = openConnection(url, TIMEOUT_MILLIS)
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw IOException("HTTP $status from $url")
            return connection.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            connection.disconnect()
        }
    }
}
