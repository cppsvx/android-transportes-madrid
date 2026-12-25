package com.vxmad.transport

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.ui.TransportApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/** The only activity. It is `singleTask`, so links that arrive while it is open come to [onNewIntent]. */
class MainActivity : ComponentActivity() {
    /** Keeps the intents that arrive before the navigation graph is ready, as after process death. */
    private val newIntents = Channel<Intent>(Channel.UNLIMITED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val intents = newIntents.receiveAsFlow()
        setContent {
            TransporteMadridTheme {
                TransportApp(newIntents = intents)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        newIntents.trySend(intent)
    }
}
