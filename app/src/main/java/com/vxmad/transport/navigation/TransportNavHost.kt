package com.vxmad.transport.navigation

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.feature.bikes.BikesScreen
import com.vxmad.transport.feature.bikes.bikesLayer
import com.vxmad.transport.feature.bus.EmtScreen
import com.vxmad.transport.feature.bus.InterurbanScreen
import com.vxmad.transport.feature.cercanias.CercaniasScreen
import com.vxmad.transport.feature.city.parking.ParkingScreen
import com.vxmad.transport.feature.city.parking.parkingLayer
import com.vxmad.transport.feature.city.weather.WeatherScreen
import com.vxmad.transport.feature.metro.MetroScreen
import com.vxmad.transport.transit.kit.alerts.AlertsScreen
import com.vxmad.transport.transit.kit.map.LineMapScreen
import com.vxmad.transport.transit.kit.map.MapScreen
import com.vxmad.transport.transit.kit.nearby.NearbyScreen
import com.vxmad.transport.transit.kit.route.RouteScreen
import com.vxmad.transport.transit.kit.search.SearchScreen
import com.vxmad.transport.transit.kit.stop.StopScreen
import com.vxmad.transport.transit.kit.timetable.TimetableScreen
import com.vxmad.transport.ui.HomeScreen
import kotlinx.coroutines.flow.Flow

/**
 * Base of every deep link, e.g. `transportemadrid://app/map`. The manifest declares no intent
 * filter for it, so only explicit intents to `MainActivity` (widgets, notifications) can use it.
 */
internal const val DEEP_LINK_BASE = "transportemadrid://app"

private const val STOP_LINK_BASE = "$DEEP_LINK_BASE/stop"

/** What the Map tab can show besides the stops. */
private val placeLayers = listOf(bikesLayer, parkingLayer)

/** The deep link of a [StopRoute]. */
internal fun stopLink(stop: StopRef): Uri =
    STOP_LINK_BASE.toUri().buildUpon().appendPath(stop.mode.name).appendPath(stop.id).build()

/** [defaultMode] is a function so that a change of it does not build the graph again. */
@Composable
fun TransportNavHost(
    navController: NavHostController,
    newIntents: Flow<Intent>,
    defaultMode: () -> TransportMode?,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = HomeGraph, modifier = modifier) {
        homeGraph(navController, defaultMode)
        mapGraph(navController, defaultMode)
        plannerGraph(navController)
        favouritesGraph(navController)
        composable<WeatherRoute>(
            deepLinks = listOf(navDeepLink<WeatherRoute>(basePath = "$DEEP_LINK_BASE/weather")),
        ) {
            WeatherScreen()
        }
        settingsGraph(navController)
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

private fun NavGraphBuilder.homeGraph(navController: NavHostController, defaultMode: () -> TransportMode?) {
    navigation<HomeGraph>(startDestination = HomeRoute) {
        composable<HomeRoute>(
            deepLinks = listOf(navDeepLink<HomeRoute>(basePath = "$DEEP_LINK_BASE/home")),
        ) {
            HomeScreen(
                onSearchClick = { navController.navigate(SearchRoute()) { launchSingleTop = true } },
                onNearbyClick = { navController.navigate(NearbyRoute) { launchSingleTop = true } },
                onAlertsClick = { navController.navigate(AlertsRoute) { launchSingleTop = true } },
                onBikesClick = { navController.navigate(BikesRoute()) { launchSingleTop = true } },
                onParkingClick = { navController.navigate(ParkingRoute) { launchSingleTop = true } },
                onFaresClick = { navController.openFares(FaresRoute(defaultMode() ?: TransportMode.METRO)) },
                onModeClick = { mode -> navController.navigate(linesRouteOf(mode)) { launchSingleTop = true } },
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
        composable<AlertsRoute> {
            AlertsScreen(
                onBack = navController::navigateUp,
                onOpenLine = navController::openLine,
                onOpenStop = navController::openStop,
            )
        }
        bikes(navController)
        composable<ParkingRoute> { ParkingScreen(onBack = navController::navigateUp) }
        nearbyStops(navController)
        stopsAndLines(navController, stopLinks = listOf(navDeepLink<StopRoute>(basePath = STOP_LINK_BASE)))
    }
}

/** The screens that open from the cards of the modes in Home. */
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
    composable<EmtRoute> {
        EmtScreen(
            onBack = navController::navigateUp,
            onSearch = { search(TransportMode.EMT_BUS) },
            onOpenLine = navController::openLine,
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

/** Each tab that opens the bikes has its own copy, as with [stopsAndLines]. */
internal fun NavGraphBuilder.bikes(navController: NavHostController) {
    composable<BikesRoute> { entry ->
        BikesScreen(onBack = navController::navigateUp, station = entry.toRoute<BikesRoute>().toStation())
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

private fun NavGraphBuilder.mapGraph(navController: NavHostController, defaultMode: () -> TransportMode?) {
    navigation<MapGraph>(startDestination = MapRoute) {
        composable<MapRoute>(
            deepLinks = listOf(navDeepLink<MapRoute>(basePath = "$DEEP_LINK_BASE/map")),
        ) {
            val startMode = defaultMode()
            // A new default mode replaces the one that the user had chosen on the map.
            key(startMode) {
                MapScreen(
                    onOpenRoute = navController::openLine,
                    startMode = startMode,
                    places = placeLayers,
                )
            }
        }
        stopsAndLines(navController)
    }
}

/**
 * Each tab with stops has its own copy of these screens, so that it stays selected inside them. Only one
 * of them can have the [stopLinks].
 */
internal fun NavGraphBuilder.stopsAndLines(
    navController: NavHostController,
    stopLinks: List<NavDeepLink> = emptyList(),
) {
    composable<StopRoute>(deepLinks = stopLinks) { entry ->
        val stop = entry.toRoute<StopRoute>().toRefOrNull()
        if (stop == null) {
            LaunchedEffect(Unit) { navController.popBackStack() }
        } else {
            StopScreen(
                stop = stop,
                onBack = navController::navigateUp,
                onOpenRoute = navController::openLine,
                onOpenFares = { navController.openFares(FaresRoute(stop)) },
            )
        }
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
            onOpenFares = { navController.openFares(FaresRoute(line.mode)) },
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
    fares(navController)
}

internal fun NavHostController.openStop(stop: StopRef) = navigate(StopRoute(stop)) { launchSingleTop = true }

internal fun NavHostController.openBikeStation(station: BikeStationRef) =
    navigate(BikesRoute(station)) { launchSingleTop = true }

private fun NavHostController.openLine(line: RouteRef) = navigate(LineRoute(line)) { launchSingleTop = true }
