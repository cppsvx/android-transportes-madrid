package com.vxmad.transport.flags

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.vxmad.transport.R
import com.vxmad.transport.core.designsystem.component.ListCell
import kotlinx.serialization.Serializable
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module
import com.vxmad.transport.transit.kit.R as KitR

// What the rest of the app uses of the flags. The release build has its own version, without the screen.

@Serializable
private data object FlagsRoute

val flagsModule = module {
    single { SavedFeatureFlags(androidContext()) } bind FeatureFlags::class
}

internal fun NavGraphBuilder.flags(navController: NavController) {
    composable<FlagsRoute> { FlagsScreen(onBack = { navController.navigateUp() }) }
}

/** The row of the settings that opens the screen of the flags. */
@Composable
internal fun FlagsRow(navController: NavController) {
    ListCell(
        title = stringResource(R.string.flags_title),
        subtitle = stringResource(R.string.flags_explanation),
        trailing = { Icon(painterResource(KitR.drawable.kit_ic_chevron_right), contentDescription = null) },
        onClick = { navController.navigate(FlagsRoute) { launchSingleTop = true } },
    )
}
