package com.vxmad.transport.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * A screen says that there is no answer after this time. The limit of a connection is not enough, because it
 * is for each address of the server: with eight addresses, a network that does not answer takes over a minute.
 */
internal val defaultAnswerTimeout = 15.seconds

/** A request that blocks its thread cannot be stopped, so it runs where nobody has to wait for it. */
private val requests = CoroutineScope(SupervisorJob())

/** Runs [load] in [dispatcher]. Throws an [IOException] if it fails, or if it does not end in [timeout]. */
internal suspend fun <T : Any> answerInTime(
    dispatcher: CoroutineDispatcher,
    timeout: Duration = defaultAnswerTimeout,
    load: suspend () -> T,
): T {
    val request = requests.async(dispatcher) { load() }
    return try {
        withTimeoutOrNull(timeout) { request.await() }
    } finally {
        request.cancel()
    } ?: throw IOException("No answer in $timeout")
}
