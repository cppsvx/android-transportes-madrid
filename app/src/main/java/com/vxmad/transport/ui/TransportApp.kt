package com.vxmad.transport.ui

import android.content.Intent
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.flags.FeatureFlags
import com.vxmad.transport.navigation.TopLevelDestination
import com.vxmad.transport.navigation.TransportNavHost
import com.vxmad.transport.transit.kit.alerts.ProvideActiveAlerts
import kotlinx.coroutines.flow.Flow
import org.koin.compose.koinInject

/**
 * The app shell: the bottom bar and the screen of the selected tab. Follows the deep links in [newIntents]. Some
 * screens start with the [defaultMode] of the user.
 */
@Composable
fun TransportApp(
    newIntents: Flow<Intent>,
    defaultMode: TransportMode?,
    navController: NavHostController = rememberNavController(),
    flags: FeatureFlags = koinInject(),
) {
    val flagsOn by flags.on.collectAsStateWithLifecycle()
    val currentDefaultMode by rememberUpdatedState(defaultMode)
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentTab = TopLevelDestination.entries.find { tab ->
        backStackEntry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            TransportBottomBar(
                tabs = TopLevelDestination.entries.filter { it.flag == null || it.flag in flagsOn },
                currentTab = currentTab,
                onTabClick = { tab ->
                    if (tab == currentTab) navController.popToStartOf(tab) else navController.navigateToTab(tab)
                },
            )
        },
    ) { innerPadding ->
        ProvideActiveAlerts {
            TransportNavHost(
                navController = navController,
                newIntents = newIntents,
                defaultMode = { currentDefaultMode },
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            )
        }
    }
}

/** Closes the screens that were opened inside the tab, if there are any. */
private fun NavHostController.popToStartOf(tab: TopLevelDestination) {
    val destination = graph.findNode(tab.route)
    val start = if (destination is NavGraph) destination.findStartDestination() else destination
    if (start != null) popBackStack(start.id, inclusive = false)
}

/** Keeps at most Home, with its screens saved, plus one tab on the back stack: back returns to Home and then exits. */
private fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun TransportBottomBar(
    tabs: List<TopLevelDestination>,
    currentTab: TopLevelDestination?,
    onTabClick: (TopLevelDestination) -> Unit,
) {
    NavigationBar {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = tab == currentTab,
                onClick = { onTabClick(tab) },
                icon = { Icon(painterResource(tab.iconRes), contentDescription = null) },
                label = { TabLabel(stringResource(tab.labelRes)) },
            )
        }
    }
}

/** Shrinks to stay on one line: with large text, a long label would break in the middle of the word. */
@Composable
private fun TabLabel(text: String) {
    Text(
        text = text,
        // With five tabs, a minimum of 8 sp cuts "Favourites" at 200 % on a screen of 360 dp.
        autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = LocalTextStyle.current.fontSize),
        maxLines = 1,
    )
}

@ThemePreviews
@Preview(fontScale = 2f, widthDp = 360)
@Composable
private fun TransportBottomBarPreview() {
    TransporteMadridTheme {
        TransportBottomBar(TopLevelDestination.entries, currentTab = TopLevelDestination.HOME, onTabClick = {})
    }
}
