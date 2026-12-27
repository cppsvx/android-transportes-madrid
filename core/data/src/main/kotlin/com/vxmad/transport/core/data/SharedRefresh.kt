package com.vxmad.transport.core.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The next screen opens before it, so a change of screen does not start again. */
private val stopTimeout = 5.seconds

/**
 * Calls [refresh] at the start and after each [interval], only while someone collects the flow. All the
 * collectors share it.
 */
internal fun <T> Flow<T>.refreshedEvery(
    interval: Duration,
    scope: CoroutineScope,
    refresh: suspend () -> Unit,
): Flow<T> = channelFlow {
    launch {
        while (true) {
            refresh()
            delay(interval)
        }
    }
    collect { send(it) }
}
    .distinctUntilChanged()
    .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeout, replayExpiration = interval), replay = 1)
