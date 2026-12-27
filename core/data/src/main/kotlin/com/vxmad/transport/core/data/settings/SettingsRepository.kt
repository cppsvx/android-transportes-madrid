package com.vxmad.transport.core.data.settings

import android.content.Context
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private const val FILE_NAME = "settings"
private const val KEY_ONBOARDING_DONE = "onboarding_done"

/** What the app remembers of the choices of the user, apart from their favourites. */
data class Settings(
    /** The user saw the introduction, or skipped it. */
    val isOnboardingDone: Boolean = false,
)

/** Keeps the [Settings] on the phone. */
class SettingsRepository(private val context: Context, private val dispatcher: CoroutineDispatcher) {
    /** Lazy because it reads a file. */
    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    val settings: Flow<Settings> = callbackFlow {
        val listener = OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().distinctUntilChanged().flowOn(dispatcher)

    suspend fun finishOnboarding() = withContext(dispatcher) {
        preferences.edit { putBoolean(KEY_ONBOARDING_DONE, true) }
    }

    private fun read() = Settings(isOnboardingDone = preferences.getBoolean(KEY_ONBOARDING_DONE, false))
}
