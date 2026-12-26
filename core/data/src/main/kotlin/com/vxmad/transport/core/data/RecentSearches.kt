package com.vxmad.transport.core.data

import android.content.Context
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private const val FILE_NAME = "searches"
private const val KEY = "recent"
private const val SEPARATOR = "\n"
private const val MAX_SEARCHES = 8

/** The last texts that the user searched for. They stay on the phone. */
class RecentSearches(private val context: Context, private val dispatcher: CoroutineDispatcher) {
    /** Lazy because it reads a file. */
    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    /** The last one first. */
    val texts: Flow<List<String>> = callbackFlow {
        val listener = OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().flowOn(dispatcher)

    suspend fun add(text: String) = withContext(dispatcher) {
        val added = text.replace(SEPARATOR, " ").trim()
        if (added.isEmpty()) return@withContext
        val others = read().filterNot { it.equals(added, ignoreCase = true) }
        preferences.edit { putString(KEY, (listOf(added) + others).take(MAX_SEARCHES).joinToString(SEPARATOR)) }
    }

    private fun read(): List<String> =
        preferences.getString(KEY, null).orEmpty().split(SEPARATOR).filter { it.isNotEmpty() }
}
