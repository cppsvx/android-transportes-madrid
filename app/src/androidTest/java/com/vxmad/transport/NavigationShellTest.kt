package com.vxmad.transport

import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.navigation.stopLink
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import com.vxmad.transport.feature.bikes.R as BikesR
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.feature.planner.R as PlannerR
import com.vxmad.transport.transit.kit.R as KitR

@RunWith(AndroidJUnit4::class)
class NavigationShellTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>

    /** The default settings, but without the introduction, which goes before the tabs. OnboardingTest is for it. */
    @Before
    fun resetSettings() = runBlocking {
        GlobalContext.get().get<SettingsRepository>().update { Settings(isOnboardingDone = true) }
    }

    @After
    fun closeActivity() = scenario.close()

    @Test
    fun everyTabOpensItsScreen() {
        launch()
        assertScreen(R.string.tab_home, R.string.home_search)

        tab(R.string.tab_map).performClick()
        assertScreen(R.string.tab_map, KitR.string.kit_map_layers)

        tab(R.string.tab_planner).performClick()
        assertScreen(R.string.tab_planner, PlannerR.string.planner_title)

        tab(R.string.tab_favourites).performClick()
        assertScreen(R.string.tab_favourites, KitR.string.kit_favourite_stops)

        // With a connection and without it.
        tab(R.string.tab_weather).performClick()
        assertScreen(R.string.tab_weather, CityR.string.weather_title)

        tab(R.string.settings_title).performClick()
        assertScreen(R.string.settings_title, R.string.settings_theme)

        tab(R.string.tab_home).performClick()
        assertScreen(R.string.tab_home, R.string.home_search)
    }

    @Test
    fun selectedTabSurvivesRecreation() {
        launch()
        tab(R.string.tab_planner).performClick()

        scenario.recreate()

        assertScreen(R.string.tab_planner, PlannerR.string.planner_title)
    }

    @Test
    fun backReturnsToHomeAndThenLeavesTheApp() {
        launch()
        tab(R.string.tab_map).performClick()
        tab(R.string.tab_favourites).performClick()
        assertScreen(R.string.tab_favourites, KitR.string.kit_favourite_stops)

        pressBack()
        assertScreen(R.string.tab_home, R.string.home_search)

        pressBackUnconditionally()
        compose.waitUntil(timeoutMillis = 5_000) {
            !scenario.state.isAtLeast(Lifecycle.State.STARTED)
        }
    }

    @Test
    fun theSearchStaysInsideHome() {
        launch()
        compose.onNodeWithText(context.getString(R.string.home_search)).performClick()
        assertScreen(R.string.tab_home, KitR.string.kit_search_hint)

        // Another tab keeps the search open, and Home returns to it.
        tab(R.string.tab_map).performClick()
        assertScreen(R.string.tab_map, KitR.string.kit_map_layers)
        tab(R.string.tab_home).performClick()
        assertScreen(R.string.tab_home, KitR.string.kit_search_hint)

        // Tapping the open tab goes back to its first screen.
        tab(R.string.tab_home).performClick()
        assertScreen(R.string.tab_home, R.string.home_search)
    }

    @Test
    fun metroOpensFromHomeWithItsOwnSearch() = assertOpensWithItsOwnSearch(KitR.string.kit_mode_metro)

    @Test
    fun cercaniasOpensFromHomeWithItsOwnSearch() = assertOpensWithItsOwnSearch(KitR.string.kit_mode_cercanias)

    @Test
    fun emtBusesOpenFromHomeWithTheirOwnSearch() = assertOpensWithItsOwnSearch(KitR.string.kit_mode_emt_bus)

    @Test
    fun interurbanBusesOpenFromHomeWithTheirOwnSearch() =
        assertOpensWithItsOwnSearch(KitR.string.kit_mode_interurban_bus)

    private fun assertOpensWithItsOwnSearch(@StringRes modeRes: Int) {
        launch()
        val mode = context.getString(modeRes)
        val searchInMode = context.getString(KitR.string.kit_search_in, mode)
        openCard(modeRes)
        tab(R.string.tab_home).assertIsSelected()

        compose.onNodeWithContentDescription(searchInMode).performClick()
        compose.onNodeWithText(searchInMode).assertIsDisplayed()

        // Home is still where the user left it.
        tab(R.string.tab_home).performClick()
        assertScreen(R.string.tab_home, modeRes)
    }

    /** A small screen does not have room for all the cards. */
    private fun openCard(@StringRes titleRes: Int) {
        val title = context.getString(titleRes)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
        compose.onNodeWithText(title).performClick()
    }

    @Test
    fun theAlertsOpenInsideHome() {
        launch()
        openCard(KitR.string.kit_alerts)
        compose.onNodeWithContentDescription(context.getString(KitR.string.kit_alerts_refresh)).assertIsDisplayed()
        tab(R.string.tab_home).assertIsSelected()

        pressBack()
        assertScreen(R.string.tab_home, KitR.string.kit_alerts)
    }

    @Test
    fun theCarParksOpenInsideHome() {
        launch()
        openCard(CityR.string.parking_title)
        compose.onNodeWithContentDescription(context.getString(CityR.string.parking_refresh)).assertIsDisplayed()
        tab(R.string.tab_home).assertIsSelected()

        pressBack()
        assertScreen(R.string.tab_home, CityR.string.parking_title)
    }

    @Test
    fun theFaresAndTheirSearchOfStationsOpenInsideHome() {
        launch()
        openCard(CityR.string.fares_title)
        val origin = context.getString(CityR.string.fares_origin)
        // The fares are read from the app first.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(origin)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(origin).performClick()
        val searchInMetro = context.getString(KitR.string.kit_search_in, context.getString(KitR.string.kit_mode_metro))
        compose.onNodeWithText(searchInMetro).assertIsDisplayed()
        tab(R.string.tab_home).assertIsSelected()

        tab(R.string.tab_home).performClick()
        assertScreen(R.string.tab_home, CityR.string.fares_title)
    }

    @Test
    fun theBikesOpenInsideHome() {
        launch()
        openCard(BikesR.string.bikes_title)
        compose.onNodeWithContentDescription(context.getString(BikesR.string.bikes_refresh)).assertIsDisplayed()
        tab(R.string.tab_home).assertIsSelected()

        pressBack()
        assertScreen(R.string.tab_home, BikesR.string.bikes_title)
    }

    @Test
    fun theNearbyStopsOfAPlaceStayInsideHome() {
        launch()
        openCard(KitR.string.kit_nearby)
        // It is there with the location and without it.
        compose.onNodeWithText(context.getString(KitR.string.kit_nearby_choose)).performClick()
        assertScreen(R.string.tab_home, KitR.string.kit_nearby_choose_title)

        pressBack()
        assertScreen(R.string.tab_home, KitR.string.kit_nearby_choose)
    }

    @Test
    fun theScreensOfThePlannerShareWhatTheUserChose() {
        launch()
        tab(R.string.tab_planner).performClick()
        compose.onNodeWithText(context.getString(PlannerR.string.planner_choose_origin)).performClick()
        compose.onNodeWithText(context.getString(KitR.string.kit_nearby_choose)).performClick()
        val usePlace = hasText(context.getString(PlannerR.string.planner_use_place)) and isEnabled()
        // The map takes a moment to be ready.
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodes(usePlace).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(usePlace).performClick()

        assertScreen(R.string.tab_planner, PlannerR.string.planner_map_place)
    }

    @Test
    fun deepLinksOpenTheirTab() {
        val screens = mapOf(
            "home" to (R.string.tab_home to R.string.home_search),
            "map" to (R.string.tab_map to KitR.string.kit_map_layers),
            "planner" to (R.string.tab_planner to PlannerR.string.planner_title),
            "favourites" to (R.string.tab_favourites to KitR.string.kit_favourite_stops),
            "weather" to (R.string.tab_weather to CityR.string.weather_title),
        )
        screens.entries.forEachIndexed { index, (path, screen) ->
            if (index > 0) scenario.close()
            launch(Uri.parse("transportemadrid://app/$path"))
            assertScreen(tabRes = screen.first, contentRes = screen.second)
        }
    }

    @Test
    fun launcherIconReturnsToTheScreenOpenedByADeepLink() {
        launch(Uri.parse("transportemadrid://app/planner"))
        assertScreen(R.string.tab_planner, PlannerR.string.planner_title)

        sendToOpenApp(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )

        assertScreen(R.string.tab_planner, PlannerR.string.planner_title)
    }

    @Test
    fun deepLinkOpensItsTabWhenTheAppIsAlreadyOpen() {
        launch()
        tab(R.string.tab_favourites).performClick()

        sendToOpenApp(Intent().setData(Uri.parse("transportemadrid://app/map")))
        assertScreen(R.string.tab_map, KitR.string.kit_map_layers)

        pressBack()
        assertScreen(R.string.tab_home, R.string.home_search)
    }

    /** It is what the widgets open. */
    @Test
    fun theLinkOfAStopOpensItInsideHome() {
        launch()
        tab(R.string.tab_map).performClick()

        sendToOpenApp(Intent().setData(stopLink(StopRef(TransportMode.CERCANIAS, "18000"))))
        tab(R.string.tab_home).assertIsSelected()
        compose.onNodeWithContentDescription(context.getString(KitR.string.kit_back)).assertIsDisplayed()

        pressBack()
        assertScreen(R.string.tab_home, R.string.home_search)
    }

    @Test
    fun theLinkOfAStopOfAnUnknownModeStaysInHome() {
        launch(Uri.parse("transportemadrid://app/stop/TRAM/1"))
        assertScreen(R.string.tab_home, R.string.home_search)
    }

    /** Starts the app again from outside, and checks that the activity already open receives it. */
    private fun sendToOpenApp(intent: Intent) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var openActivity: MainActivity
        scenario.onActivity { openActivity = it }
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        context.startActivity(
            intent.setClass(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        val resumedActivity = instrumentation.waitForMonitorWithTimeout(monitor, 5_000)
        instrumentation.removeMonitor(monitor)
        assertSame(openActivity, resumedActivity)
    }

    /** CLEAR_TASK makes Navigation handle the link in place instead of restarting the activity. */
    private fun launch(deepLink: Uri? = null) {
        val intent = Intent(context, MainActivity::class.java)
            .setData(deepLink)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        scenario = ActivityScenario.launch(intent)
    }

    private fun tab(@StringRes labelRes: Int) =
        compose.onNode(hasText(context.getString(labelRes)) and isSelectable())

    private fun assertScreen(@StringRes tabRes: Int, @StringRes contentRes: Int) {
        tab(tabRes).assertIsSelected()
        val content = context.getString(contentRes)
        // The map has buttons with an icon, and no text. The title of the weather has a town, which can be any.
        val matcher = hasText(content.substringBefore('%'), substring = '%' in content) or
            hasContentDescription(content)
        // The favourites are read first, and the weather can wait for the location.
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(matcher).assertIsDisplayed()
    }
}
