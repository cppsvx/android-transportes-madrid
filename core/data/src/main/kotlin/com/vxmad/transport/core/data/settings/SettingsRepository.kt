package com.vxmad.transport.core.data.settings

import android.content.Context
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import androidx.core.content.edit
import com.vxmad.transport.core.common.CercaniasArea
import com.vxmad.transport.core.common.TransportMode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val FILE_NAME = "settings"
private const val KEY_ONBOARDING_DONE = "onboarding_done"
private const val KEY_THEME = "theme"
private const val KEY_DEFAULT_MODE = "default_mode"
private const val KEY_MOBILE_DATA = "mobile_data"
private const val KEY_ALERTS_CITY = "alerts_city"

/** Keeps the [Settings] on the phone. */
class SettingsRepository(private val context: Context, private val dispatcher: CoroutineDispatcher) {
    /** Lazy because it reads a file. */
    private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

    /** So that two changes at once do not undo each other. */
    private val mutex = Mutex()

    val settings: Flow<Settings> = callbackFlow {
        val listener = OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().distinctUntilChanged().flowOn(dispatcher)

    suspend fun update(change: (Settings) -> Settings) = withContext(dispatcher) {
        mutex.withLock { write(change(read())) }
    }

    suspend fun finishOnboarding() = update { it.copy(isOnboardingDone = true) }

    /** A choice that this version of the app does not know, as after a backup of a newer one, is the default. */
    private fun read(): Settings {
        val theme = preferences.getString(KEY_THEME, null)
        val mode = preferences.getString(KEY_DEFAULT_MODE, null)
        val city = preferences.getString(KEY_ALERTS_CITY, null)
        return Settings(
            isOnboardingDone = preferences.getBoolean(KEY_ONBOARDING_DONE, false),
            theme = ThemeChoice.entries.find { it.name == theme } ?: ThemeChoice.SYSTEM,
            defaultMode = TransportMode.entries.find { it.name == mode },
            usesMobileData = preferences.getBoolean(KEY_MOBILE_DATA, false),
            alertsCity = CercaniasArea.entries.find { it.name == city },
        )
    }

    private fun write(settings: Settings) = preferences.edit {
        putBoolean(KEY_ONBOARDING_DONE, settings.isOnboardingDone)
        putString(KEY_THEME, settings.theme.name)
        putString(KEY_DEFAULT_MODE, settings.defaultMode?.name)
        putBoolean(KEY_MOBILE_DATA, settings.usesMobileData)
        putString(KEY_ALERTS_CITY, settings.alertsCity?.name)
    }
}
