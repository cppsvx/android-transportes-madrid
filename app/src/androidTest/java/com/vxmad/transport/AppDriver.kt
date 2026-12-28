package com.vxmad.transport

import android.content.Context
import android.content.Intent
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
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FeedStatusRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import com.vxmad.transport.feature.planner.R as PlannerR
import com.vxmad.transport.transit.kit.R as KitR

/** Opens the real app and finds its way in it by the texts of its resources, in any language. */
internal class AppDriver(private val compose: ComposeTestRule, private val timeoutMillis: Long) {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private var scenario: ActivityScenario<MainActivity>? = null

    /** A null [needsData] is that it does not matter. */
    fun open(path: String, needsData: Boolean? = null) {
        close()
        val statuses = GlobalContext.get().get<FeedStatusRepository>()
        val hasData = TransportMode.entries.map { runBlocking { statuses.status(it).first() }.updatedAt != null }
        assumeTrue("The data is not that of the test", needsData == null || hasData.all { it == needsData })
        val intent = Intent(context, MainActivity::class.java)
            .setData(Uri.parse("transportemadrid://app/$path"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        scenario = ActivityScenario.launch(intent)
        waitFor(R.string.tab_home)
    }

    fun close() {
        scenario?.close()
        scenario = null
    }

    fun search(name: String) {
        waitFor { hasSetTextAction() }
        compose.onNode(hasSetTextAction()).performTextInput(name)
        // The same name can be in the recent searches, which are there until the results arrive.
        waitFor { hasText(it.resources.getQuantityString(KitR.plurals.kit_search_count, 2).substringAfter("%d"), true) }
        waitFor { resultNamed(name) }
        // It closes the keyboard, which leaves little room for the results if the text is large.
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitForIdle()
    }

    fun openResult(name: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(resultNamed(name))
        compose.onAllNodes(resultNamed(name)).onFirst().performClick()
    }

    /** From the list of the lines of Cercanías. */
    fun openLine(name: String) {
        waitFor { lineNamed(name) }
        compose.onAllNodes(lineNamed(name)).onFirst().performClick()
        waitFor(KitR.string.kit_line_hours_from)
    }

    fun searchJourneys(origin: String, destination: String) {
        open("planner", needsData = true)
        listOf(
            PlannerR.string.planner_choose_origin to origin,
            PlannerR.string.planner_choose_destination to destination,
        ).forEach { (rowRes, stop) ->
            waitFor(rowRes)
            click(rowRes)
            waitFor(PlannerR.string.planner_search_stop)
            click(PlannerR.string.planner_search_stop)
            search(stop)
            openResult(stop)
        }
        waitFor(PlannerR.string.planner_search)
        // It can be behind the tabs if the text is large.
        compose.onNode(textOf(PlannerR.string.planner_search)).performScrollTo().performClick()
        waitFor(PlannerR.string.planner_journeys)
        // How long a journey takes. What is below depends on how many there are at this hour.
        waitFor { journey() }
    }

    fun journey(): SemanticsMatcher =
        hasText(context.getString(PlannerR.string.planner_minutes).substringAfter("%d"), substring = true)

    fun click(@StringRes textRes: Int) {
        compose.onAllNodes(textOf(textRes)).onFirst().performClick()
    }

    fun clickIcon(@StringRes nameRes: Int) {
        compose.onNode(hasContentDescription(context.getString(nameRes))).performClick()
    }

    fun isShown(@StringRes textRes: Int): Boolean =
        compose.onAllNodes(textOf(textRes)).fetchSemanticsNodes().isNotEmpty()

    fun scrollTo(@StringRes textRes: Int) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(textOf(textRes))
    }

    fun waitFor(@StringRes textRes: Int) = waitFor { textOf(textRes) }

    fun waitFor(matcher: (Context) -> SemanticsMatcher) {
        val expected = matcher(context)
        try {
            compose.waitUntil(timeoutMillis) { compose.onAllNodes(expected).fetchSemanticsNodes().isNotEmpty() }
        } catch (_: ComposeTimeoutException) {
            throw ComposeTimeoutException("No ${expected.description} in: ${textsOnScreen()}")
        }
    }

    private fun resultNamed(name: String) = hasText(name) and hasClickAction() and !hasSetTextAction()

    private fun lineNamed(name: String) =
        hasContentDescription(context.getString(KitR.string.kit_line, name), substring = true)

    private fun textsOnScreen(): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString() }

    /** Those with a value are compared up to it. */
    private fun textOf(@StringRes textRes: Int) =
        hasText(context.getString(textRes).substringBefore('%'), substring = '%' in context.getString(textRes))
}
