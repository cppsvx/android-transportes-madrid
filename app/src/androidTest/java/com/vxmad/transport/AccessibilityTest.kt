package com.vxmad.transport

import android.os.Build
import android.view.inspector.WindowInspector
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import com.google.android.apps.common.testing.accessibility.framework.checks.TextContrastCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.TouchTargetSizeCheck
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.core.data.settings.ThemeChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import com.vxmad.transport.feature.bikes.R as BikesR
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.feature.planner.R as PlannerR
import com.vxmad.transport.transit.kit.R as KitR

/** A list can be very long, and its rows are all alike. */
private const val MAX_PAGES = 6

/**
 * The contrast, the size of the targets and the names of what is on every screen, in both themes, with the
 * checks of Google's Accessibility Scanner. It also looks for texts that are cut.
 *
 * They run with the text size of the device, so run them with 200 % (docs/testing/TEST_PLAN.md, F24). They need
 * Android 14, the data of every mode and a connection.
 */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = AppDriver(compose, timeoutMillis = 30_000L)
    private val settings = GlobalContext.get().get<SettingsRepository>()
    private lateinit var original: Settings
    private val problems = mutableSetOf<String>()

    /** Its screenshots are what the contrast is measured on. */
    private val validator = AccessibilityValidator()
        .setRunChecksFromRootView(true)
        .setCaptureScreenshots(true)
        .setThrowExceptionForErrors(false)

    @Before
    fun skipTheIntroduction() {
        assumeTrue("It needs Android 14", Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        original = runBlocking { settings.settings.first() }
    }

    @After
    fun restore() {
        app.close()
        if (::original.isInitialized) runBlocking { settings.update { original } }
    }

    @Test
    fun home() = inBothThemes {
        app.open("home", needsData = true)
        checkAllPages("Home")
    }

    @Test
    fun searchAndStop() = inBothThemes {
        openFromHome(R.string.home_search)
        app.search("Nuevos Ministerios")
        checkAllPages("Search")
        app.openResult("Nuevos Ministerios")
        app.waitFor(KitR.string.kit_fares)
        checkAllPages("Stop of Metro")
        app.open("stop/CERCANIAS/18000")
        app.waitFor(KitR.string.kit_timetable_updated)
        checkAllPages("Stop of Cercanías")
    }

    @Test
    fun line() = inBothThemes {
        app.open("home", needsData = true)
        app.scrollTo(KitR.string.kit_mode_cercanias)
        app.click(KitR.string.kit_mode_cercanias)
        app.waitFor(KitR.string.kit_stations)
        checkAllPages("Lines")
        app.openLine("C4")
        checkAllPages("Line")
    }

    @Test
    fun map() = inBothThemes {
        app.open("map", needsData = true)
        app.waitFor { hasContentDescription(it.getString(KitR.string.kit_map_layers)) }
        check("Map")
        app.clickIcon(KitR.string.kit_map_layers)
        app.waitFor(KitR.string.kit_mode_metro)
        check("Layers of the map")
    }

    @Test
    fun planner() = inBothThemes {
        app.open("planner", needsData = true)
        checkAllPages("Planner")
        app.searchJourneys("Aluche", "Nuevos Ministerios")
        checkAllPages("Journeys")
        compose.onAllNodes(app.journey() and hasClickAction()).onFirst().performClick()
        app.waitFor(PlannerR.string.planner_show_on_map)
        checkAllPages("Journey")
    }

    @Test
    fun cityServices() = inBothThemes {
        openFromHome(KitR.string.kit_alerts)
        app.waitFor(KitR.string.kit_alerts_updated)
        checkAllPages("Alerts")
        openFromHome(BikesR.string.bikes_title)
        check("Bikes")
        openFromHome(CityR.string.parking_title)
        check("Map of car parks")
        app.click(CityR.string.parking_view_list)
        app.waitFor(CityR.string.parking_rates_from)
        checkAllPages("Car parks")
        openFromHome(CityR.string.fares_title)
        app.waitFor(CityR.string.fares_origin)
        checkAllPages("Fares")
        app.open("weather")
        app.waitFor(CityR.string.weather_tomorrow)
        checkAllPages("Weather")
    }

    @Test
    fun nearbyAndFavourites() = inBothThemes {
        openFromHome(KitR.string.kit_nearby)
        checkAllPages("Nearby")
        app.open("favourites")
        check("Favourites")
    }

    @Test
    fun settingsAndIntroduction() = inBothThemes {
        app.open("home", needsData = true)
        app.click(R.string.settings_title)
        app.waitFor(R.string.settings_theme)
        checkAllPages("Settings")
        // The app goes to the introduction by itself.
        runBlocking { settings.update { it.copy(isOnboardingDone = false) } }
        app.waitFor(R.string.onboarding_next)
        while (app.isShown(R.string.onboarding_next)) {
            checkAllPages("Introduction")
            app.click(R.string.onboarding_next)
        }
        app.waitFor(R.string.onboarding_start)
        checkAllPages("End of the introduction")
    }

    private fun openFromHome(@StringRes buttonRes: Int) {
        app.open("home", needsData = true)
        app.scrollTo(buttonRes)
        app.click(buttonRes)
    }

    private fun inBothThemes(visit: () -> Unit) {
        listOf(ThemeChoice.LIGHT, ThemeChoice.DARK).forEach { theme ->
            runBlocking { settings.update { it.copy(isOnboardingDone = true, theme = theme) } }
            visit()
        }
        assertEquals(problems.joinToString("\n"), 0, problems.size)
    }

    /**
     * What is on the screen now, and what is below it. There is always a check after moving the list: it waits for
     * the list to stop. A list that is left stretched at its end draws for ever, and the screen cannot be closed.
     */
    private fun checkAllPages(screen: String) {
        check(screen)
        repeat(MAX_PAGES - 1) {
            val list = compose.onAllNodes(hasMoreBelow())
            if (list.fetchSemanticsNodes().isEmpty()) return
            list.onFirst().performTouchInput { swipeUp(durationMillis = 600) }
            check(screen, isScrolled = true)
        }
    }

    private fun check(screen: String, isScrolled: Boolean = false) {
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val window = WindowInspector.getGlobalWindowViews().last()
        problems += compose.runOnUiThread { validator.checkAndReturnResults(window) }
            .filter { it.type == AccessibilityCheckResultType.ERROR || it.type == AccessibilityCheckResultType.WARNING }
            .filterNot { it.isContrastOfDisabled() || it.isCutByAList(isScrolled) }
            .map { result ->
                val name = result.element?.run { text ?: contentDescription } ?: result.element?.boundsInScreen
                "$screen: ${result.type} ${result.accessibilityHierarchyCheck?.simpleName}, «$name»: ${result.message}"
            }
        problems += compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), true)
            .fetchSemanticsNodes().filter { it.isCut() }
            .map { "$screen: cut text, «${it.config.getOrNull(SemanticsProperties.Text)}»" }
    }

    /** The WCAG does not ask for contrast in what cannot be used. */
    private fun AccessibilityViewCheckResult.isContrastOfDisabled() =
        accessibilityHierarchyCheck == TextContrastCheck::class.java && withParents().any { it.isEnabled == false }

    /**
     * A row that is only partly on the screen is whole after moving the list. Its area is also counted over the
     * targets next to the list, which do not move and were already checked before scrolling.
     */
    private fun AccessibilityViewCheckResult.isCutByAList(isScrolled: Boolean): Boolean {
        val bounds = element?.boundsInScreen
        val list = withParents().drop(1)
            .firstOrNull { it.isScrollable == true && it.className != "android.widget.HorizontalScrollView" }
            ?.boundsInScreen
        return if (bounds == null || list == null) {
            isScrolled && accessibilityHierarchyCheck == TouchTargetSizeCheck::class.java
        } else {
            bounds.top <= list.top || bounds.bottom >= list.bottom
        }
    }

    private fun AccessibilityViewCheckResult.withParents(): Sequence<ViewHierarchyElement> {
        val first: ViewHierarchyElement? = element
        return generateSequence(first) { it.parentView }
    }

    private fun SemanticsNode.isCut(): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.any { layout ->
            // Not hasVisualOverflow: its width is the one that was offered to the text.
            layout.didOverflowHeight || (0 until layout.lineCount).any { line ->
                layout.isLineEllipsized(line) ||
                    layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1
            }
        }
    }

    private fun hasMoreBelow() = SemanticsMatcher("has more below") { node ->
        val range = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        range != null && range.value() < range.maxValue()
    } and (hasScrollToNodeAction() or SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
}
