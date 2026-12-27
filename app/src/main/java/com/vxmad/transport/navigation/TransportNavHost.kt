package com.vxmad.transport.navigation

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.vxmad.transport.R
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.feature.bus.InterurbanScreen
import com.vxmad.transport.feature.cercanias.CercaniasScreen
import com.vxmad.transport.feature.metro.MetroScreen
import com.vxmad.transport.feature.planner.ChoosePlaceScreen
import com.vxmad.transport.feature.planner.JourneysScreen
import com.vxmad.transport.feature.planner.PlaceChoice
import com.vxmad.transport.feature.planner.PlannerScreen
import com.vxmad.transport.feature.planner.PlannerViewModel
import com.vxmad.transport.transit.kit.map.LineMapScreen
import com.vxmad.transport.transit.kit.map.MapScreen
import com.vxmad.transport.transit.kit.nearby.NearbyScreen
import com.vxmad.transport.transit.kit.route.RouteScreen
import com.vxmad.transport.transit.kit.search.SearchScreen
import com.vxmad.transport.transit.kit.stop.StopScreen
import com.vxmad.transport.transit.kit.timetable.TimetableScreen
import com.vxmad.transport.ui.HomeScreen
import com.vxmad.transport.ui.PlaceholderScreen
import kotlinx.coroutines.flow.Flow
import org.koin.androidx.compose.koinViewModel
import com.vxmad.transport.feature.planner.R as PlannerR

/**
 * Base of every deep link, e.g. `transportemadrid://app/map`. The manifest declares no intent
 * filter for it, so only explicit intents to `MainActivity` (widgets, notifications) can use it.
 */
private const val DEEP_LINK_BASE = "transportemadrid://app"

@Composable
fun TransportNavHost(
    navController: NavHostController,
    newIntents: Flow<Intent>,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = HomeGraph, modifier = modifier) {
        homeGraph(navController)
        mapGraph(navController)
        plannerGraph(navController)
        composable<FavouritesRoute>(
            deepLinks = listOf(navDeepLink<FavouritesRoute>(basePath = "$DEEP_LINK_BASE/favourites")),
        ) {
            PlaceholderScreen(
                titleRes = R.string.tab_favourites,
                messageRes = R.string.placeholder_favourites,
            )
        }
    }

    // After NavHost, which sets the graph that handleDeepLink needs.
    LaunchedEffect(navController, newIntents) {
        newIntents.collect { intent ->
            // With both flags Navigation follows the link in place; with only NEW_TASK it restarts the activity.
            val inPlace = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            navController.handleDeepLink(Intent(intent).addFlags(inPlace))
        }
    }
}

private fun NavGraphBuilder.homeGraph(navController: NavHostController) {
    navigation<HomeGraph>(startDestination = HomeRoute) {
        composable<HomeRoute>(
            deepLinks = listOf(navDeepLink<HomeRoute>(basePath = "$DEEP_LINK_BASE/home")),
        ) {
            HomeScreen(
                onSearchClick = { navController.navigate(SearchRoute()) { launchSingleTop = true } },
                onNearbyClick = { navController.navigate(NearbyRoute) { launchSingleTop = true } },
                onOpenStop = navController::openStop,
                modeScreens = mapOf(
                    TransportMode.METRO to { navController.navigate(MetroRoute) { launchSingleTop = true } },
                    TransportMode.CERCANIAS to { navController.navigate(CercaniasRoute) { launchSingleTop = true } },
                    TransportMode.INTERURBAN_BUS to {
                        navController.navigate(InterurbanRoute) { launchSingleTop = true }
                    },
                ),
            )
        }
        modes(navController)
        composable<SearchRoute> { entry ->
            SearchScreen(
                onBack = navController::navigateUp,
                onOpenStop = navController::openStop,
                mode = entry.toRoute<SearchRoute>().toMode(),
                onShowOnMap = { stop -> navController.navigate(StopOnMapRoute(stop)) { launchSingleTop = true } },
            )
        }
        composable<StopOnMapRoute> { entry ->
            MapScreen(
                onOpenRoute = navController::openLine,
                focus = entry.toRoute<StopOnMapRoute>().toRef(),
                onBack = navController::navigateUp,
            )
        }
        nearbyStops(navController)
        stopsAndLines(navController)
    }
}

/** The screens that open from the rows of the modes in Home. */
private fun NavGraphBuilder.modes(navController: NavHostController) {
    fun search(mode: TransportMode) = navController.navigate(SearchRoute(mode)) { launchSingleTop = true }
    composable<MetroRoute> {
        MetroScreen(
            onBack = navController::navigateUp,
            onSearch = { search(TransportMode.METRO) },
            onOpenLine = navController::openLine,
        )
    }
    composable<CercaniasRoute> {
        CercaniasScreen(
            onBack = navController::navigateUp,
            onSearch = { search(TransportMode.CERCANIAS) },
            onOpenLine = navController::openLine,
            onOpenStop = navController::openStop,
        )
    }
    composable<InterurbanRoute> {
        InterurbanScreen(
            onBack = navController::navigateUp,
            onSearch = { search(TransportMode.INTERURBAN_BUS) },
            onOpenLine = navController::openLine,
        )
    }
}

/** The stops near the user, or near a place that they choose on a map. */
private fun NavGraphBuilder.nearbyStops(navController: NavHostController) {
    val chooseOnMap = { navController.navigate(PlaceOnMapRoute) { launchSingleTop = true } }
    composable<NearbyRoute> {
        NearbyScreen(
            onBack = navController::navigateUp,
            onOpenStop = navController::openStop,
            onChooseOnMap = chooseOnMap,
        )
    }
    composable<PlaceOnMapRoute> {
        MapScreen(
            onOpenRoute = navController::openLine,
            onBack = navController::navigateUp,
            onChoosePlace = { place -> navController.navigate(NearPlaceRoute(place)) { launchSingleTop = true } },
        )
    }
    composable<NearPlaceRoute> { entry ->
        NearbyScreen(
            onBack = navController::navigateUp,
            onOpenStop = navController::openStop,
            onChooseOnMap = chooseOnMap,
            place = entry.toRoute<NearPlaceRoute>().toPoint(),
        )
    }
}

private fun NavGraphBuilder.mapGraph(navController: NavHostController) {
    navigation<MapGraph>(startDestination = MapRoute) {
        composable<MapRoute>(
            deepLinks = listOf(navDeepLink<MapRoute>(basePath = "$DEEP_LINK_BASE/map")),
        ) {
            MapScreen(onOpenRoute = navController::openLine)
        }
        stopsAndLines(navController)
    }
}

private fun NavGraphBuilder.plannerGraph(navController: NavHostController) {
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
            JourneysScreen(onBack = navController::navigateUp, viewModel = navController.plannerViewModel(entry))
        }
        placeOfJourney(navController)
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

/** Each tab with stops has its own copy of these screens, so that it stays selected inside them. */
private fun NavGraphBuilder.stopsAndLines(navController: NavHostController) {
    composable<StopRoute> { entry ->
        StopScreen(
            stop = entry.toRoute<StopRoute>().toRef(),
            onBack = navController::navigateUp,
            onOpenRoute = navController::openLine,
        )
    }
    composable<LineRoute> { entry ->
        val line = entry.toRoute<LineRoute>().toRef()
        RouteScreen(
            route = line,
            onBack = navController::navigateUp,
            onOpenStop = navController::openStop,
            onOpenTimetable = { timetable ->
                navController.navigate(TimetableRoute(timetable)) { launchSingleTop = true }
            },
            onShowOnMap = { directionId ->
                navController.navigate(LineOnMapRoute(line, directionId)) { launchSingleTop = true }
            },
        )
    }
    composable<LineOnMapRoute> { entry ->
        val line = entry.toRoute<LineOnMapRoute>()
        LineMapScreen(
            route = line.toRef(),
            directionId = line.directionId,
            onBack = navController::navigateUp,
            onOpenRoute = navController::openLine,
        )
    }
    composable<TimetableRoute> { entry ->
        TimetableScreen(timetable = entry.toRoute<TimetableRoute>().toRef(), onBack = navController::navigateUp)
    }
}

private fun NavHostController.openStop(stop: StopRef) = navigate(StopRoute(stop)) { launchSingleTop = true }

private fun NavHostController.openLine(line: RouteRef) = navigate(LineRoute(line)) { launchSingleTop = true }
