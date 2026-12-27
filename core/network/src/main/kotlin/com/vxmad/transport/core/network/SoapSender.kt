package com.vxmad.transport.core.network

import java.io.IOException
import java.net.HttpURLConnection

/** As for the texts: the user is waiting. */
private const val TIMEOUT_MILLIS = 10_000

/** Asks a SOAP service. */
fun interface SoapSender {
    /** Gives the answer to the [envelope] for the [action] of the service. It blocks. */
    @Throws(IOException::class)
    fun send(url: String, action: String, envelope: String): String
}

class HttpSoapSender : SoapSender {
    override fun send(url: String, action: String, envelope: String): String {
        val connection = openConnection(url, TIMEOUT_MILLIS)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "text/xml; charset=utf-8")
            connection.setRequestProperty("SOAPAction", "\"$action\"")
            connection.outputStream.use { it.write(envelope.encodeToByteArray()) }
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw IOException("HTTP $status from $url")
            return connection.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            connection.disconnect()
        }
    }
}
