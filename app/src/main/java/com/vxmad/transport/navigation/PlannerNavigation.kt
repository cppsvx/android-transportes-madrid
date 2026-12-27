package com.vxmad.transport.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.vxmad.transport.feature.planner.ChoosePlaceScreen
import com.vxmad.transport.feature.planner.JourneysScreen
import com.vxmad.transport.feature.planner.PlaceChoice
import com.vxmad.transport.feature.planner.PlannerScreen
import com.vxmad.transport.feature.planner.PlannerViewModel
import com.vxmad.transport.feature.planner.journey.JourneyNavigation
import com.vxmad.transport.feature.planner.journey.JourneyScreen
import com.vxmad.transport.feature.planner.journey.RideMapScreen
import com.vxmad.transport.transit.kit.map.MapScreen
import com.vxmad.transport.transit.kit.search.SearchScreen
import org.koin.androidx.compose.koinViewModel
import com.vxmad.transport.feature.planner.R as PlannerR

internal fun NavGraphBuilder.plannerGraph(navController: NavHostController) {
    navigation<PlannerGraph>(startDestination = PlannerRoute) {
        composable<PlannerRoute>(
            deepLinks = listOf(navDeepLink<PlannerRoute>(basePath = "$DEEP_LINK_BASE/planner")),
        ) { entry ->
            PlannerScreen(
                onChoosePlace = { navController.navigate(ChoosePlaceRoute(it)) { launchSingleTop = true } },
                onSearch = { navController.navigate(JourneysRoute) { launchSingleTop = true } },
                viewModel = navController.plannerViewModel(entry),
            )
        }
        composable<JourneysRoute> { entry ->
            JourneysScreen(
                onBack = navController::navigateUp,
                onOpen = { navController.navigate(JourneyRoute(it)) { launchSingleTop = true } },
                viewModel = navController.plannerViewModel(entry),
            )
        }
        placeOfJourney(navController)
        journey(navController)
        stopsAndLines(navController)
    }
}

/** One of the journeys of [JourneysRoute]. */
private fun NavGraphBuilder.journey(navController: NavHostController) {
    val navigation = JourneyNavigation(
        onBack = { navController.navigateUp() },
        onMissing = { navController.popBackStack<JourneysRoute>(inclusive = false) },
        onOpenStop = navController::openStop,
    )
    composable<JourneyRoute> { entry ->
        val index = entry.toRoute<JourneyRoute>().index
        JourneyScreen(
            index = index,
            navigation = navigation,
            onShowOnMap = { leg -> navController.navigate(RideOnMapRoute(index, leg)) { launchSingleTop = true } },
            planner = navController.plannerViewModel(entry),
        )
    }
    composable<RideOnMapRoute> { entry ->
        val ride = entry.toRoute<RideOnMapRoute>()
        RideMapScreen(
            journey = ride.journey,
            leg = ride.leg,
            navigation = navigation,
            planner = navController.plannerViewModel(entry),
        )
    }
}

/** The screens to choose where a journey starts or ends. After that, all of them return to the form. */
private fun NavGraphBuilder.placeOfJourney(navController: NavHostController) {
    fun finish() = navController.popBackStack<PlannerRoute>(inclusive = false)
    composable<ChoosePlaceRoute> { entry ->
        val end = entry.toRoute<ChoosePlaceRoute>().toEnd()
        ChoosePlaceScreen(
            end = end,
            onBack = navController::navigateUp,
            onSearchStop = { navController.navigate(ChooseStopRoute(end)) { launchSingleTop = true } },
            onChooseOnMap = { navController.navigate(ChooseOnMapRoute(end)) { launchSingleTop = true } },
            onChosen = { finish() },
            viewModel = navController.plannerViewModel(entry),
        )
    }
    composable<ChooseStopRoute> { entry ->
        val planner = navController.plannerViewModel(entry)
        SearchScreen(
            onBack = navController::navigateUp,
            onOpenStop = { stop -> planner.choose(entry.toRoute<ChooseStopRoute>().toEnd(), stop) { finish() } },
        )
    }
    composable<ChooseOnMapRoute> { entry ->
        val planner = navController.plannerViewModel(entry)
        MapScreen(
            onOpenRoute = {},
            onBack = navController::navigateUp,
            onChoosePlace = { place ->
                planner.choose(entry.toRoute<ChooseOnMapRoute>().toEnd(), PlaceChoice.OnMap(place))
                finish()
            },
            chooseLabel = stringResource(PlannerR.string.planner_use_place),
        )
    }
}

/** The one that all the screens of the planner share, while its tab has any of them. */
@Composable
private fun NavHostController.plannerViewModel(entry: NavBackStackEntry): PlannerViewModel {
    val graph = remember(entry) { getBackStackEntry<PlannerGraph>() }
    return koinViewModel(viewModelStoreOwner = graph)
}
