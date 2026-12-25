package com.vxmad.transport.core.network

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/** Without it, Android sends the model of the phone. */
private const val USER_AGENT = "transit-app/1.0"

private val json = Json {
    ignoreUnknownKeys = true
    // A null where there should be a value counts as a missing value.
    coerceInputValues = true
}

/** A connection that has not been used yet. The caller must disconnect it. */
internal fun openConnection(url: String, timeoutMillis: Int): HttpURLConnection =
    (URI(url).toURL().openConnection() as HttpURLConnection).apply {
        connectTimeout = timeoutMillis
        readTimeout = timeoutMillis
        setRequestProperty("User-Agent", USER_AGENT)
    }

/** Reads a JSON document. One with unexpected content is an [IOException] too. */
internal fun <T> TextFetcher.decode(url: String, type: DeserializationStrategy<T>): T {
    val text = fetch(url)
    return try {
        json.decodeFromString(type, text)
    } catch (e: SerializationException) {
        throw IOException("Unexpected content from $url", e)
    }
}
