package com.vxmad.transport.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import com.vxmad.transport.ui.FavouritesScreen

/** The Favourites tab. The stops and the bike stations open inside it. */
internal fun NavGraphBuilder.favouritesGraph(navController: NavHostController) {
    navigation<FavouritesGraph>(startDestination = FavouritesRoute) {
        composable<FavouritesRoute>(
            deepLinks = listOf(navDeepLink<FavouritesRoute>(basePath = "$DEEP_LINK_BASE/favourites")),
        ) {
            FavouritesScreen(
                onOpenStop = navController::openStop,
                onOpenBikeStation = navController::openBikeStation,
            )
        }
        bikes(navController)
        stopsAndLines(navController)
    }
}
