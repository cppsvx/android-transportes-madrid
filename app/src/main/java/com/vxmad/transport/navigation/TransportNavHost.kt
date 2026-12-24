package com.vxmad.transport.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import com.vxmad.transport.R
import com.vxmad.transport.ui.HomeScreen
import com.vxmad.transport.ui.PlaceholderScreen

/**
 * Base of every deep link, e.g. `transportemadrid://app/map`. The manifest declares no intent
 * filter for it, so only explicit intents to `MainActivity` (widgets, notifications) can use it.
 */
private const val DEEP_LINK_BASE = "transportemadrid://app"

@Composable
fun TransportNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = HomeRoute, modifier = modifier) {
        composable<HomeRoute>(
            deepLinks = listOf(navDeepLink<HomeRoute>(basePath = "$DEEP_LINK_BASE/home")),
        ) {
            HomeScreen()
        }
        composable<MapRoute>(
            deepLinks = listOf(navDeepLink<MapRoute>(basePath = "$DEEP_LINK_BASE/map")),
        ) {
            PlaceholderScreen(titleRes = R.string.tab_map, messageRes = R.string.placeholder_map)
        }
        composable<PlannerRoute>(
            deepLinks = listOf(navDeepLink<PlannerRoute>(basePath = "$DEEP_LINK_BASE/planner")),
        ) {
            PlaceholderScreen(
                titleRes = R.string.tab_planner,
                messageRes = R.string.placeholder_planner,
            )
        }
        composable<FavouritesRoute>(
            deepLinks = listOf(navDeepLink<FavouritesRoute>(basePath = "$DEEP_LINK_BASE/favourites")),
        ) {
            PlaceholderScreen(
                titleRes = R.string.tab_favourites,
                messageRes = R.string.placeholder_favourites,
            )
        }
    }
}
