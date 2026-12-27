package com.vxmad.transport.ui

import androidx.compose.runtime.Composable
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.ui.onboarding.OnboardingScreen

/**
 * Shows the introduction the first time, and [app] after it. A link that opened the app waits until then.
 * Nothing until the [settings] are read, so that the introduction does not flash.
 */
@Composable
fun AppStart(settings: Settings?, onFinishOnboarding: () -> Unit, app: @Composable () -> Unit) {
    when (settings?.isOnboardingDone) {
        null -> Unit
        false -> OnboardingScreen(onFinish = onFinishOnboarding)
        true -> app()
    }
}
