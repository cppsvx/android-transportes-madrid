package com.vxmad.transport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Backs what is around every screen: whether the introduction goes first. */
class MainViewModel(private val repository: SettingsRepository) : ViewModel() {
    /** Null until they are read, which takes a moment. */
    val settings: StateFlow<Settings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    fun finishOnboarding() {
        viewModelScope.launch { repository.finishOnboarding() }
    }
}
