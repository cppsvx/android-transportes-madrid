package com.vxmad.transport.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.vxmad.transport.flags.FlagsRow
import com.vxmad.transport.flags.flags
import com.vxmad.transport.ui.settings.LicencesScreen
import com.vxmad.transport.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute

/** The credits of the data, and the licences of the software. */
@Serializable
data object LicencesRoute

/** The settings, and the screens that open from them. */
internal fun NavGraphBuilder.settings(navController: NavHostController) {
    composable<SettingsRoute> {
        SettingsScreen(
            onBack = navController::navigateUp,
            onOpenLicences = { navController.navigate(LicencesRoute) { launchSingleTop = true } },
            debugRow = { FlagsRow(navController) },
        )
    }
    flags(navController)
    composable<LicencesRoute> { LicencesScreen(onBack = navController::navigateUp) }
}
