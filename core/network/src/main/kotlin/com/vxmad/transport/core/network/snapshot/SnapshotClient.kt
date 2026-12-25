package com.vxmad.transport.core.network.snapshot

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.decode
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

private const val BUFFER_SIZE = 64 * 1024

/** Downloads the snapshots that :tools:snapshots publishes in [baseUrl]. Its functions block. */
class SnapshotClient(
    private val fetcher: TextFetcher,
    private val downloader: FileDownloader,
    private val baseUrl: String,
) {
    @Throws(IOException::class)
    fun manifest(mode: TransportMode): SnapshotManifest =
        fetcher.decode("$baseUrl/${SnapshotManifest.nameFor(mode)}", SnapshotManifest.serializer())

    /**
     * Saves the database of [manifest] in [target], already decompressed. Throws an [IOException]
     * if its checksum is wrong. [onProgress] is called often, and can throw to cancel it.
     */
    @Throws(IOException::class)
    fun download(manifest: SnapshotManifest, target: File, onProgress: () -> Unit) {
        val compressed = File(target.path + ".gz")
        try {
            downloader.download("$baseUrl/${manifest.file}", compressed, known = null, onProgress)
            val checksum = compressed.sha256(onProgress)
            if (checksum != manifest.sha256) {
                throw IOException("Bad checksum of ${manifest.file}: $checksum instead of ${manifest.sha256}")
            }
            target.outputStream().use { output ->
                GZIPInputStream(compressed.inputStream(), BUFFER_SIZE).use { input ->
                    input.forEachBlock(onProgress) { buffer, count -> output.write(buffer, 0, count) }
                }
            }
        } finally {
            compressed.delete()
        }
    }
}

/** In lower-case hexadecimal. */
fun File.sha256(onProgress: () -> Unit = {}): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        input.forEachBlock(onProgress) { buffer, count -> digest.update(buffer, 0, count) }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private inline fun InputStream.forEachBlock(onProgress: () -> Unit, action: (ByteArray, Int) -> Unit) {
    val buffer = ByteArray(BUFFER_SIZE)
    while (true) {
        onProgress()
        val count = read(buffer)
        if (count < 0) return
        action(buffer, count)
    }
}
