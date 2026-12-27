package com.vxmad.transport

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.data.settings.ThemeChoice
import com.vxmad.transport.transit.kit.AppTheme
import com.vxmad.transport.ui.AppStart
import com.vxmad.transport.ui.TransportApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The only activity. It is `singleTask`, so links that arrive while it is open come to [onNewIntent]. */
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModel()

    /** Keeps the intents that arrive before the navigation graph is ready, as after process death. */
    private val newIntents = Channel<Intent>(Channel.UNLIMITED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val intents = newIntents.receiveAsFlow()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            AppTheme(settings?.theme ?: ThemeChoice.SYSTEM) {
                AppStart(settings, onFinishOnboarding = viewModel::finishOnboarding) {
                    TransportApp(newIntents = intents, defaultMode = settings?.defaultMode)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        newIntents.trySend(intent)
    }
}
