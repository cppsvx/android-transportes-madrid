package com.vxmad.transport

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.ui.theme.TransporteMadridTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val viewModel: TransportModesViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TransporteMadridTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    TransportModeList(
                        modes = viewModel.modes,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}

/** Placeholder content until the navigation shell (F00-T3) replaces it. */
@Composable
fun TransportModeList(modes: List<TransportMode>, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        modes.forEach { mode ->
            Text(text = stringResource(mode.nameRes))
        }
    }
}

@get:StringRes
private val TransportMode.nameRes: Int
    get() = when (this) {
        TransportMode.METRO -> R.string.mode_metro
        TransportMode.CERCANIAS -> R.string.mode_cercanias
        TransportMode.EMT_BUS -> R.string.mode_emt_bus
        TransportMode.INTERURBAN_BUS -> R.string.mode_interurban_bus
    }

@Preview(showBackground = true)
@Composable
fun TransportModeListPreview() {
    TransporteMadridTheme {
        TransportModeList(modes = TransportMode.entries)
    }
}
