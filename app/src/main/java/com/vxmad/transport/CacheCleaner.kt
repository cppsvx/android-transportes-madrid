package com.vxmad.transport

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "CacheCleaner"

enum class CleaningState { IDLE, RUNNING, DONE, FAILED }

/**
 * Deletes what the app has downloaded, and downloads the timetables again. What the user saved stays. It
 * runs in the [scope] of the app, because it can wait for a download, and the user can leave the screen.
 */
class CacheCleaner(
    /** Each one deletes a part. */
    private val parts: List<suspend () -> Unit>,
    private val downloadAgain: suspend () -> Unit,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(CleaningState.IDLE)
    val state: StateFlow<CleaningState> = _state.asStateFlow()

    fun clear() {
        if (_state.value == CleaningState.RUNNING) return
        _state.value = CleaningState.RUNNING
        scope.launch {
            // One that fails, for example because the storage is full, does not stop the others.
            val results = parts.map { hasCleared(it) }
            downloadAgain()
            _state.value = if (false in results) CleaningState.FAILED else CleaningState.DONE
        }
    }

    /** The user has seen how it ended. */
    fun forget() {
        if (_state.value != CleaningState.RUNNING) _state.value = CleaningState.IDLE
    }

    @Suppress("TooGenericExceptionCaught") // The database of Android and that of the map fail in many ways.
    private suspend fun hasCleared(clear: suspend () -> Unit): Boolean = try {
        clear()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Cannot clear a part of the cache", e)
        false
    }
}
