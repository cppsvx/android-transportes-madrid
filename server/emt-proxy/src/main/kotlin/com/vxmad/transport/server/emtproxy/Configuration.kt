package com.vxmad.transport.server.emtproxy

private const val DEFAULT_PORT = 8080

/** EMT gives 25,000 calls a day to an account without a registered app. */
private const val DEFAULT_DAILY_LIMIT = 20_000

/**
 * The settings, from environment variables (server/emt-proxy/README.md). It is not a data class,
 * whose toString would show the key.
 */
internal class Configuration(environment: Map<String, String>) {
    val port = environment.number("PORT", DEFAULT_PORT)
    val dailyLimit = environment.number("EMT_DAILY_LIMIT", DEFAULT_DAILY_LIMIT)
    val emtUrl = environment["EMT_URL"] ?: "https://openapi.emtmadrid.es"

    /**
     * Where the platform writes the address of the caller. Set it only behind a platform that does,
     * because otherwise callers could choose their address.
     */
    val clientAddressHeader: String? = environment["CLIENT_ADDRESS_HEADER"]

    /** The headers of the login. */
    val credentials: Map<String, String> =
        environment.credentials("X-ClientId" to "EMT_CLIENT_ID", "passKey" to "EMT_PASS_KEY")
            ?: environment.credentials("email" to "EMT_EMAIL", "password" to "EMT_PASSWORD")
            ?: throw IllegalArgumentException("Set EMT_CLIENT_ID and EMT_PASS_KEY, or EMT_EMAIL and EMT_PASSWORD")
}

private fun Map<String, String>.number(name: String, default: Int): Int {
    val text = get(name) ?: return default
    return requireNotNull(text.toIntOrNull()?.takeIf { it > 0 }) { "$name must be a positive number" }
}

/** Null if any of the variables is missing. */
private fun Map<String, String>.credentials(vararg variablesByHeader: Pair<String, String>): Map<String, String>? =
    variablesByHeader.toMap()
        .mapValues { (_, variable) -> get(variable).orEmpty() }
        .filterValues { it.isNotBlank() }
        .takeIf { it.size == variablesByHeader.size }
