package com.vxmad.transport

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.core.content.getSystemService
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.core.data.settings.ThemeChoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/** Applies the settings that are not of a screen, when the app starts and each time that they change. */
class SettingsEffects(
    private val context: Context,
    private val repository: SettingsRepository,
    private val refresher: FeedRefresher,
    private val scope: CoroutineScope,
) {
    fun start() {
        // The first download starts when the introduction ends.
        repository.settings.filter { it.isOnboardingDone }
            .map { it.usesMobileData }
            .distinctUntilChanged()
            .onEach(refresher::schedule)
            .launchIn(scope)
        repository.settings.map { it.theme }.distinctUntilChanged().onEach(::tellSystem).launchIn(scope)
    }

    /** Android remembers it, and uses it for the window that it shows before the app draws anything. */
    private fun tellSystem(theme: ThemeChoice) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val mode = when (theme) {
            ThemeChoice.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemeChoice.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeChoice.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        context.getSystemService<UiModeManager>()?.setApplicationNightMode(mode)
    }
}
