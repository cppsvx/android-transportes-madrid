package com.vxmad.transport.core.data

import android.content.Context
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import androidx.core.content.edit
import com.vxmad.transport.core.common.StopRef
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private const val FILE_NAME = "stop_directions"
private const val NO_DIRECTION = -1

/** The direction that the user chose at each stop. It stays on the phone. */
class StopDirections(private val context: Context, private val dispatcher: CoroutineDispatcher) {
    /** Lazy because it reads a file. */
    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    /** Null if the user wants all of them, or has not chosen. */
    fun direction(stop: StopRef): Flow<Int?> = callbackFlow {
        val listener = OnSharedPreferenceChangeListener { _, key -> if (key == stop.key) trySend(read(stop)) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(read(stop))
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().flowOn(dispatcher)

    suspend fun choose(stop: StopRef, directionId: Int?) = withContext(dispatcher) {
        preferences.edit { if (directionId == null) remove(stop.key) else putInt(stop.key, directionId) }
    }

    private fun read(stop: StopRef): Int? = preferences.getInt(stop.key, NO_DIRECTION).takeIf { it != NO_DIRECTION }

    private val StopRef.key get() = "${mode.name}/$id"
}
