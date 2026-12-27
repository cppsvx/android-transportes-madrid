package com.vxmad.transport.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.feature.city.fares.FaresScreen
import com.vxmad.transport.feature.city.fares.FaresViewModel
import com.vxmad.transport.transit.kit.search.SearchScreen
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** The fares, and the search of the stations of a trip, which returns to them. */
internal fun NavGraphBuilder.fares(navController: NavHostController) {
    composable<FaresRoute> { entry ->
        FaresScreen(
            onBack = navController::navigateUp,
            onChooseStation = { navController.navigate(ChooseFareStationRoute(it)) { launchSingleTop = true } },
            viewModel = faresViewModel(entry),
        )
    }
    composable<ChooseFareStationRoute> { entry ->
        val fares = faresViewModel(remember(entry) { navController.getBackStackEntry<FaresRoute>() })
        SearchScreen(
            onBack = navController::navigateUp,
            onOpenStop = { stop ->
                fares.choose(entry.toRoute<ChooseFareStationRoute>().toEnd(), stop.id)
                navController.popBackStack<FaresRoute>(inclusive = false)
            },
            mode = TransportMode.METRO,
        )
    }
}

internal fun NavHostController.openFares(fares: FaresRoute) = navigate(fares) { launchSingleTop = true }

/** The one of the fares that are open in [entry]. */
@Composable
private fun faresViewModel(entry: NavBackStackEntry): FaresViewModel =
    koinViewModel(viewModelStoreOwner = entry) { parametersOf(entry.toRoute<FaresRoute>().toStart()) }
