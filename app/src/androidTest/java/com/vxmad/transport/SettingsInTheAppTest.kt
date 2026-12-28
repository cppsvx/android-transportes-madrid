package com.vxmad.transport

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.core.data.settings.ThemeChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.transit.kit.R as KitR

/** What the settings change in the rest of the app, with the real map and the real cache. */
@RunWith(AndroidJUnit4::class)
class SettingsInTheAppTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository by lazy { GlobalContext.get().get<SettingsRepository>() }
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun openTheSettings() {
        runBlocking { repository.update { Settings(isOnboardingDone = true) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor(R.string.home_search)
        compose.onNodeWithContentDescription(context.getString(R.string.settings_title)).performClick()
        waitFor(R.string.settings_theme)
    }

    @After
    fun closeActivity() {
        scenario.close()
        runBlocking { repository.update { Settings(isOnboardingDone = true) } }
    }

    @Test
    fun thePreferredTransportChangesTheMapAndTheFaresAtOnce() {
        val cercanias = context.getString(KitR.string.kit_mode_cercanias)
        choose(KitR.string.kit_mode_cercanias)
        compose.waitUntil { runBlocking { repository.settings.first() }.defaultMode == TransportMode.CERCANIAS }

        tab(R.string.tab_map).performClick()
        compose.onNodeWithContentDescription(context.getString(KitR.string.kit_map_layers)).performClick()
        compose.onNode(hasText(cercanias) and isToggleable()).assertIsOn()
        compose.onNode(hasText(context.getString(KitR.string.kit_mode_metro)) and isToggleable()).assertIsOff()
        pressBack()

        tab(R.string.tab_home).performClick()
        compose.onNodeWithContentDescription(context.getString(KitR.string.kit_back)).performClick()
        waitFor(R.string.home_search)
        compose.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText(context.getString(CityR.string.fares_title)))
        compose.onNodeWithText(context.getString(CityR.string.fares_title)).performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(cercanias) and isSelectable()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText(cercanias) and isSelectable()).assertIsSelected()
    }

    @Test
    fun theDownloadedDataIsDeletedAndTheSettingsStay() {
        choose(R.string.settings_theme_dark)
        choose(R.string.settings_clear)
        compose.onNodeWithText(context.getString(R.string.settings_clear_confirm)).performClick()

        // It can wait for a download that was running.
        waitFor(R.string.settings_clear_done, timeoutMillis = 120_000)
        val expected = Settings(isOnboardingDone = true, theme = ThemeChoice.DARK)
        assertEquals(expected, runBlocking { repository.settings.first() })
    }

    @Test
    fun theLicencesOpenFromTheSettings() {
        choose(R.string.licences_title)
        compose.onNodeWithText(context.getString(R.string.licences_maplibre)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aFlagHidesItsTabWithoutRestarting() {
        choose(R.string.flags_title)
        choose(R.string.flags_favourites_tab)
        tab(R.string.tab_favourites).assertDoesNotExist()

        choose(R.string.flags_reset)
        tab(R.string.tab_favourites).assertIsDisplayed()
    }

    private fun choose(@StringRes textRes: Int) =
        compose.onNodeWithText(context.getString(textRes)).performScrollTo().performClick()

    private fun tab(@StringRes labelRes: Int) =
        compose.onNode(hasText(context.getString(labelRes)) and isSelectable())

    private fun waitFor(@StringRes textRes: Int, timeoutMillis: Long = 5_000) =
        compose.waitUntil(timeoutMillis = timeoutMillis) {
            compose.onAllNodes(hasText(context.getString(textRes))).fetchSemanticsNodes().isNotEmpty()
        }
}
