package com.vxmad.transport.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.vxmad.transport.R
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object MapRoute

@Serializable
data object PlannerRoute

@Serializable
data object FavouritesRoute

/** The tabs of the bottom bar, in display order. */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    HOME(HomeRoute, R.string.tab_home, R.drawable.ic_home),
    MAP(MapRoute, R.string.tab_map, R.drawable.ic_map),
    PLANNER(PlannerRoute, R.string.tab_planner, R.drawable.ic_planner),
    FAVOURITES(FavouritesRoute, R.string.tab_favourites, R.drawable.ic_favourites),
}
