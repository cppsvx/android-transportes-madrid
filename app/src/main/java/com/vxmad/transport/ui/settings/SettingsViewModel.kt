package com.vxmad.transport.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.CacheCleaner
import com.vxmad.transport.CleaningState
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Backs the settings screen. Each change is saved at once, and the rest of the app follows it. */
class SettingsViewModel(private val repository: SettingsRepository, private val cleaner: CacheCleaner) : ViewModel() {
    /** Null until they are read. */
    val settings: StateFlow<Settings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    val cleaning: StateFlow<CleaningState> = cleaner.state

    fun update(change: (Settings) -> Settings) {
        viewModelScope.launch { repository.update(change) }
    }

    fun clearCache() = cleaner.clear()

    override fun onCleared() = cleaner.forget()
}
