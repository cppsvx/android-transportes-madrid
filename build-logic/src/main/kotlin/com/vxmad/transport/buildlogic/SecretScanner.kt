package com.vxmad.transport.buildlogic

/**
 * The text of a file in UTF-8 or UTF-16, which is what `>` writes in Windows PowerShell 5.1.
 *
 * `>>` adds UTF-16 to files in any encoding, without a mark. Read as UTF-8, that is ordinary text with
 * a null after each ASCII character, so the nulls are removed.
 */
internal fun ByteArray.decodeText(): String {
    val charset = if (startsWith(0xFF, 0xFE) || startsWith(0xFE, 0xFF)) Charsets.UTF_16 else Charsets.UTF_8
    return toString(charset).replace("\u0000", "")
}

private fun ByteArray.startsWith(first: Int, second: Int): Boolean =
    size >= 2 && this[0] == first.toByte() && this[1] == second.toByte()

/** Finds secrets in files that Git tracks. Its messages never contain the secret itself. */
class SecretScanner(knownSecrets: Set<String>) {
    private val searchableSecrets = knownSecrets.filter { it.length >= MIN_SECRET_LENGTH }

    /** Describes why the file at [path] must not be in Git because of its name, or returns null. */
    fun checkName(path: String): String? {
        val name = path.substringAfterLast('/')
        val isForbidden = name in forbiddenNames || name.substringAfterLast('.') in forbiddenExtensions
        return if (isForbidden) "$path: this file must not be in Git" else null
    }

    /** Describes every line of [text] that holds a secret. */
    fun checkContent(path: String, text: String): List<String> =
        text.lineSequence().withIndex().mapNotNull { (index, line) ->
            findSecret(line)?.let { kind -> "$path:${index + 1}: $kind" }
        }.toList()

    private fun findSecret(line: String): String? =
        if (searchableSecrets.any { it in line }) {
            "a value from ${BuildKeys.FILE_NAME}"
        } else {
            secretPatterns.entries.find { (_, pattern) -> pattern.containsMatchIn(line) }?.key
        }

    companion object {
        /** Shorter values would match ordinary text. */
        const val MIN_SECRET_LENGTH = 8

        private val forbiddenNames = setOf(BuildKeys.FILE_NAME, "local.properties", "keystore.properties")
        private val forbiddenExtensions = setOf("jks", "keystore", "p12", "pfx")
        private val secretPatterns = mapOf(
            "a private key" to Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
            "a Google API key" to Regex("AIza[0-9A-Za-z_-]{35}"),
            "an AWS access key" to Regex("AKIA[0-9A-Z]{16}"),
            "a GitHub token" to Regex("gh[pousr]_[0-9A-Za-z]{36}"),
        )
    }
}
