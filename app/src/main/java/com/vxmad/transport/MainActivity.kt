package com.vxmad.transport

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vxmad.transport.ui.TransportApp
import com.vxmad.transport.ui.theme.TransporteMadridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TransporteMadridTheme {
                TransportApp()
            }
        }
    }
}
