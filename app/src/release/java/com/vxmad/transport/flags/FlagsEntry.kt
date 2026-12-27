package com.vxmad.transport.flags

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.dsl.module

// The debug build has a screen to change the flags. Here they always have their default.

val flagsModule = module {
    single<FeatureFlags> {
        object : FeatureFlags {
            override val on = MutableStateFlow(defaultFlags)
        }
    }
}

@Suppress("UnusedReceiverParameter", "UNUSED_PARAMETER")
internal fun NavGraphBuilder.flags(navController: NavController) = Unit

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun FlagsRow(navController: NavController) = Unit
