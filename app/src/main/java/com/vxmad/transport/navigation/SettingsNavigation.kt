package com.vxmad.transport.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.vxmad.transport.flags.FlagsRow
import com.vxmad.transport.flags.flags
import com.vxmad.transport.ui.settings.LicencesScreen
import com.vxmad.transport.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

/** The Settings tab: [SettingsRoute], where it starts, and the screens that open from it. */
@Serializable
data object SettingsGraph

@Serializable
data object SettingsRoute

/** The credits of the data, and the licences of the software. */
@Serializable
data object LicencesRoute

internal fun NavGraphBuilder.settingsGraph(navController: NavHostController) {
    navigation<SettingsGraph>(startDestination = SettingsRoute) {
        composable<SettingsRoute> {
            SettingsScreen(
                onOpenLicences = { navController.navigate(LicencesRoute) { launchSingleTop = true } },
                debugRow = { FlagsRow(navController) },
            )
        }
        flags(navController)
        composable<LicencesRoute> { LicencesScreen(onBack = navController::navigateUp) }
    }
}
