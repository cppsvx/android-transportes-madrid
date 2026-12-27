package com.vxmad.transport.flags

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val FILE_NAME = "feature_flags"

/**
 * The flags of a debug build, which its screen can change. Only the changes are saved, so a new default
 * reaches the flags that nobody touched. It reads its small file on the main thread, which is fine in debug.
 */
class SavedFeatureFlags(context: Context) : FeatureFlags {
    private val preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    private val _on = MutableStateFlow(read())
    override val on: StateFlow<Set<FeatureFlag>> = _on.asStateFlow()

    fun set(flag: FeatureFlag, isOn: Boolean) {
        preferences.edit { putBoolean(flag.name, isOn) }
        _on.value = read()
    }

    /** Returns every flag to its default. */
    fun reset() {
        preferences.edit { clear() }
        _on.value = read()
    }

    private fun read() = FeatureFlag.entries.filter { preferences.getBoolean(it.name, it.isOnByDefault) }.toSet()
}
