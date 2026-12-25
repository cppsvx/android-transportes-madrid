package com.vxmad.transport.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SecretScannerTest {
    private val scanner = SecretScanner(setOf("my-known-secret", "short"))

    @Test
    fun `files that hold secrets are rejected by name`() {
        assertNotNull(scanner.checkName("secrets.properties"))
        assertNotNull(scanner.checkName("app/upload.jks"))
        assertNull(scanner.checkName("secrets.properties.example"))
        assertNull(scanner.checkName("gradle.properties"))
    }

    @Test
    fun `a known secret is reported with its line and without its value`() {
        assertEquals(
            listOf("Api.kt:2: a value from secrets.properties"),
            scanner.checkContent("Api.kt", "first line\nkey=my-known-secret"),
        )
    }

    // The samples are built at run time, or this file would fail the check itself.
    @Test
    fun `common secret formats are found`() {
        val samples = mapOf(
            "a private key" to "-----BEGIN RSA " + "PRIVATE KEY-----",
            "a Google API key" to "AIza" + "a".repeat(35),
            "an AWS access key" to "AKIA" + "A".repeat(16),
            "a GitHub token" to "ghp_" + "a".repeat(36),
        )

        samples.forEach { (kind, sample) ->
            assertEquals(listOf("f:1: $kind"), scanner.checkContent("f", sample))
        }
    }

    @Test
    fun `a secret is found in every encoding that PowerShell writes`() {
        val secretLine = "key=my-known-secret"
        val littleEndianMark = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
        val text = "año\r\n$secretLine\r\n"
        val files = mapOf(
            "UTF-8" to text.toByteArray(),
            "UTF-16 little endian" to littleEndianMark + text.toByteArray(Charsets.UTF_16LE),
            "UTF-16 big endian" to text.toByteArray(Charsets.UTF_16),
            "UTF-16 added to UTF-8" to "first line\n".toByteArray() + secretLine.toByteArray(Charsets.UTF_16LE),
        )

        files.forEach { (encoding, bytes) ->
            assertEquals(
                encoding,
                listOf("f:2: a value from secrets.properties"),
                scanner.checkContent("f", bytes.decodeText()),
            )
        }
    }

    @Test
    fun `ordinary text and very short values are not reported`() {
        assertEquals(emptyList<String>(), scanner.checkContent("f", "a short text"))
    }
}
