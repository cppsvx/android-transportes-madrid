package com.vxmad.transport.core.network

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

private const val TIMEOUT_MILLIS = 30_000
private const val BUFFER_SIZE = 64 * 1024

/** Without it, Android sends the model of the phone. */
private const val USER_AGENT = "transit-app/1.0"

/** What a server says to recognise a version of a file. */
data class FileVersion(val etag: String?, val lastModified: String?)

fun interface FileDownloader {
    /**
     * Saves the file at [url] in [target] and returns its version. Returns null, without touching
     * [target], if the server says that it has not changed since [known].
     *
     * It blocks. [onProgress] is called often, and can throw to cancel the download.
     */
    @Throws(IOException::class)
    fun download(url: String, target: File, known: FileVersion?, onProgress: () -> Unit): FileVersion?
}

class HttpFileDownloader : FileDownloader {
    override fun download(url: String, target: File, known: FileVersion?, onProgress: () -> Unit): FileVersion? {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            known?.etag?.let { connection.setRequestProperty("If-None-Match", it) }
            known?.lastModified?.let { connection.setRequestProperty("If-Modified-Since", it) }
            return when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> null
                HttpURLConnection.HTTP_OK -> connection.save(target, onProgress)
                else -> throw IOException("HTTP $status from $url")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun HttpURLConnection.save(target: File, onProgress: () -> Unit): FileVersion {
        var size = 0L
        inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    onProgress()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    size += count
                }
            }
        }
        if (contentLengthLong >= 0 && size != contentLengthLong) {
            throw IOException("Incomplete download: $size of $contentLengthLong bytes from $url")
        }
        return FileVersion(etag = getHeaderField("ETag"), lastModified = getHeaderField("Last-Modified"))
    }
}
