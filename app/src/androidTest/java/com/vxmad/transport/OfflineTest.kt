package com.vxmad.transport

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FeedStatusRepository
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import com.vxmad.transport.core.designsystem.R as DesignR
import com.vxmad.transport.core.map.R as MapR
import com.vxmad.transport.feature.bikes.R as BikesR
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.feature.planner.R as PlannerR
import com.vxmad.transport.transit.kit.R as KitR

/**
 * Every screen in airplane mode (docs/testing/TEST_PLAN.md, F23). The tests run only on a device that is already
 * offline: they change neither its connection nor its data. Some need the data of every mode, and others none.
 *
 * With `-e network broken`, they also run with a network that does not answer (section 4.2 of the plan).
 */
@RunWith(AndroidJUnit4::class)
class OfflineTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val isNetworkBroken = InstrumentationRegistry.getArguments().getString("network") == "broken"

    /** More than what the map waits for its background. Without an answer, a request ends after 15 seconds. */
    private val timeoutMillis = if (isNetworkBroken) 30_000L else 20_000L
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun skipTheIntroduction() {
        val network = context.getSystemService(ConnectivityManager::class.java).activeNetwork
        assumeTrue("It has a connection", network == null || isNetworkBroken)
        runBlocking { GlobalContext.get().get<SettingsRepository>().update { Settings(isOnboardingDone = true) } }
    }

    @After
    fun closeActivity() {
        scenario?.close()
    }

    @Test
    fun homeSaysThatThereIsNoWeather() {
        open("home", needsData = true)
        scrollTo(CityR.string.weather_title)
        waitFor(CityR.string.weather_unavailable)
        scrollTo(R.string.home_timetables)
    }

    @Test
    fun aStopShowsItsTimetableAndSaysThatThereIsNoRealTime() {
        open("stop/CERCANIAS/18000", needsData = true)
        waitFor(KitR.string.kit_live_unavailable)
        waitFor(KitR.string.kit_timetable_updated)
    }

    @Test
    fun theSearchWorks() {
        open("home", needsData = true)
        click(R.string.home_search)
        search("Nuevos Ministerios")
    }

    @Test
    fun theLinesAndTheirStopsWork() {
        open("home", needsData = true)
        scrollTo(KitR.string.kit_mode_cercanias)
        click(KitR.string.kit_mode_cercanias)
        waitFor { hasContentDescription(it.getString(KitR.string.kit_line, "C4"), substring = true) }
        compose.onAllNodes(hasContentDescription(context.getString(KitR.string.kit_line, "C4"), substring = true))
            .onFirst().performClick()
        waitFor(KitR.string.kit_line_hours_from)
    }

    @Test
    fun thePlannerFindsJourneys() {
        open("planner", needsData = true)
        listOf(
            PlannerR.string.planner_choose_origin to "Aluche",
            PlannerR.string.planner_choose_destination to "Nuevos Ministerios",
        ).forEach { (rowRes, stop) ->
            waitFor(rowRes)
            click(rowRes)
            waitFor(PlannerR.string.planner_search_stop)
            click(PlannerR.string.planner_search_stop)
            search(stop)
            compose.onAllNodes(hasText(stop) and hasClickAction() and !hasSetTextAction()).onFirst().performClick()
        }
        waitFor(PlannerR.string.planner_search)
        click(PlannerR.string.planner_search)
        waitFor(PlannerR.string.planner_journeys)
        // How long a journey takes. What is below depends on how many there are at this hour.
        waitFor { hasText(it.getString(PlannerR.string.planner_minutes).substringAfter("%d"), substring = true) }
    }

    /** The background is the one that was seen with a connection, so it needs a visit to the map before. */
    @Test
    fun theMapHasItsStopsAndItsBackground() {
        open("map", needsData = true)
        waitFor { hasText(it.getString(MapR.string.map_credit_openstreetmap), substring = true) }
        // The map says that it has no background only after looking for it.
        assertThrows(ComposeTimeoutException::class.java) { waitFor(MapR.string.map_background_failed) }
    }

    @Test
    fun theAlertsSayThatTheyAreNotAvailable() {
        open("home", needsData = true)
        click(KitR.string.kit_alerts)
        waitFor(KitR.string.kit_alerts_unavailable)
        click(DesignR.string.designsystem_retry)
        waitFor(KitR.string.kit_alerts_unavailable)
    }

    @Test
    fun theBikesSayThatTheyAreNotAvailable() {
        open("home")
        click(BikesR.string.bikes_title)
        waitFor(BikesR.string.bikes_unavailable)
        click(DesignR.string.designsystem_retry)
        waitFor(BikesR.string.bikes_unavailable)
    }

    @Test
    fun theCarParksAreThereWithoutTheirFreeSpaces() {
        open("home")
        click(CityR.string.parking_title)
        waitFor(CityR.string.parking_free_unavailable)
        waitFor(DesignR.string.designsystem_retry)
        click(CityR.string.parking_view_list)
        waitFor(CityR.string.parking_rates_from)
    }

    @Test
    fun theFaresAreInTheApp() {
        open("home")
        click(CityR.string.fares_title)
        waitFor(CityR.string.fares_origin)
    }

    @Test
    fun withoutDataTheScreensSayThatTheDownloadWaits() {
        listOf<Pair<String, () -> Unit>>(
            "home" to { click(R.string.home_search) },
            "home" to { click(KitR.string.kit_alerts) },
            "home" to {
                scrollTo(KitR.string.kit_mode_cercanias)
                click(KitR.string.kit_mode_cercanias)
            },
            "map" to {},
            "stop/CERCANIAS/18000" to {},
        ).forEachIndexed { index, (path, steps) ->
            open(path, needsData = false)
            steps()
            // The first tap asks for all the modes, or for one of them. The next screens already see it.
            if (index == 0) {
                waitFor(KitR.string.kit_search_no_stops)
                click(DesignR.string.designsystem_retry)
            }
            waitFor(KitR.string.kit_search_waiting)
            scenario?.close()
        }
    }

    /** A null [needsData] is that it does not matter. */
    private fun open(path: String, needsData: Boolean? = null) {
        val statuses = GlobalContext.get().get<FeedStatusRepository>()
        val hasData = TransportMode.entries.map { runBlocking { statuses.status(it).first() }.updatedAt != null }
        assumeTrue("The data is not that of the test", needsData == null || hasData.all { it == needsData })
        val intent = Intent(context, MainActivity::class.java)
            .setData(Uri.parse("transportemadrid://app/$path"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        scenario = ActivityScenario.launch(intent)
        waitFor(R.string.tab_home)
    }

    private fun search(name: String) {
        waitFor { hasSetTextAction() }
        compose.onNode(hasSetTextAction()).performTextInput(name)
        waitFor { hasText(name) and hasClickAction() and !hasSetTextAction() }
    }

    private fun click(@StringRes textRes: Int) = compose.onAllNodes(textOf(textRes)).onFirst().performClick()

    private fun scrollTo(@StringRes textRes: Int) =
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(textOf(textRes))

    private fun waitFor(@StringRes textRes: Int) = waitFor { textOf(textRes) }

    private fun waitFor(matcher: (Context) -> SemanticsMatcher) {
        val expected = matcher(context)
        try {
            compose.waitUntil(timeoutMillis) { compose.onAllNodes(expected).fetchSemanticsNodes().isNotEmpty() }
        } catch (_: ComposeTimeoutException) {
            throw ComposeTimeoutException("No ${expected.description} in: ${textsOnScreen()}")
        }
    }

    private fun textsOnScreen(): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString() }

    /** Those with a value are compared up to it. */
    private fun textOf(@StringRes textRes: Int) =
        hasText(context.getString(textRes).substringBefore('%'), substring = '%' in context.getString(textRes))
}
