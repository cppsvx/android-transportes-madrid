package com.vxmad.transport

import android.net.ConnectivityManager
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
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
    private val app = AppDriver(compose, timeoutMillis = if (isNetworkBroken) 30_000L else 20_000L)

    @Before
    fun skipTheIntroduction() {
        val network = context.getSystemService(ConnectivityManager::class.java).activeNetwork
        assumeTrue("It has a connection", network == null || isNetworkBroken)
        runBlocking { GlobalContext.get().get<SettingsRepository>().update { Settings(isOnboardingDone = true) } }
    }

    @After
    fun closeActivity() = app.close()

    @Test
    fun theWeatherSaysThatItIsNotAvailable() {
        app.open("weather")
        app.waitFor(CityR.string.weather_unavailable)
        app.click(DesignR.string.designsystem_retry)
        app.waitFor(CityR.string.weather_unavailable)
    }

    @Test
    fun aStopShowsItsTimetableAndSaysThatThereIsNoRealTime() {
        app.open("stop/CERCANIAS/18000", needsData = true)
        app.waitFor(KitR.string.kit_live_unavailable)
        app.waitFor(KitR.string.kit_timetable_updated)
    }

    @Test
    fun theSearchWorks() {
        app.open("home", needsData = true)
        app.click(R.string.home_search)
        app.search("Nuevos Ministerios")
    }

    @Test
    fun theLinesAndTheirStopsWork() {
        app.open("home", needsData = true)
        app.scrollTo(KitR.string.kit_mode_cercanias)
        app.click(KitR.string.kit_mode_cercanias)
        app.openLine("C4")
    }

    @Test
    fun thePlannerFindsJourneys() = app.searchJourneys("Aluche", "Nuevos Ministerios")

    /** The background is the one that was seen with a connection, so it needs a visit to the map before. */
    @Test
    fun theMapHasItsStopsAndItsBackground() {
        app.open("map", needsData = true)
        app.waitFor { hasText(it.getString(MapR.string.map_credit_openstreetmap), substring = true) }
        // The map says that it has no background only after looking for it.
        assertThrows(ComposeTimeoutException::class.java) { app.waitFor(MapR.string.map_background_failed) }
    }

    @Test
    fun theAlertsSayThatTheyAreNotAvailable() {
        app.open("home", needsData = true)
        app.scrollTo(KitR.string.kit_alerts)
        app.click(KitR.string.kit_alerts)
        app.waitFor(KitR.string.kit_alerts_unavailable)
        app.click(DesignR.string.designsystem_retry)
        app.waitFor(KitR.string.kit_alerts_unavailable)
    }

    @Test
    fun theBikesSayThatTheyAreNotAvailable() {
        app.open("home")
        app.scrollTo(BikesR.string.bikes_title)
        app.click(BikesR.string.bikes_title)
        app.waitFor(BikesR.string.bikes_unavailable)
        app.click(DesignR.string.designsystem_retry)
        app.waitFor(BikesR.string.bikes_unavailable)
    }

    @Test
    fun theCarParksAreThereWithoutTheirFreeSpaces() {
        app.open("home")
        app.scrollTo(CityR.string.parking_title)
        app.click(CityR.string.parking_title)
        app.waitFor(CityR.string.parking_free_unavailable)
        app.waitFor(DesignR.string.designsystem_retry)
        app.click(CityR.string.parking_view_list)
        app.waitFor(CityR.string.parking_rates_from)
    }

    @Test
    fun theFaresAreInTheApp() {
        app.open("home")
        app.scrollTo(CityR.string.fares_title)
        app.click(CityR.string.fares_title)
        app.waitFor(CityR.string.fares_origin)
    }

    @Test
    fun withoutDataTheScreensSayThatTheDownloadWaits() {
        listOf<Pair<String, () -> Unit>>(
            "home" to { app.click(R.string.home_search) },
            "home" to {
                app.scrollTo(KitR.string.kit_alerts)
                app.click(KitR.string.kit_alerts)
            },
            "home" to {
                app.scrollTo(KitR.string.kit_mode_cercanias)
                app.click(KitR.string.kit_mode_cercanias)
            },
            "map" to {},
            "stop/CERCANIAS/18000" to {},
        ).forEachIndexed { index, (path, steps) ->
            app.open(path, needsData = false)
            steps()
            // The first tap asks for all the modes, or for one of them. The next screens already see it.
            if (index == 0) {
                app.waitFor(KitR.string.kit_search_no_stops)
                app.click(DesignR.string.designsystem_retry)
            }
            app.waitFor(KitR.string.kit_search_waiting)
            app.close()
        }
    }
}
