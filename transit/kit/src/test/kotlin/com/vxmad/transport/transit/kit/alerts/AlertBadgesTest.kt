package com.vxmad.transport.transit.kit.alerts

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.AlertRepository
import com.vxmad.transport.core.data.LinesAndStops
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.network.gtfsrt.AlertSource
import com.vxmad.transport.core.network.gtfsrt.GtfsRtClient
import com.vxmad.transport.transit.kit.departures.previewDepartures
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.lines.LineStations
import com.vxmad.transport.transit.kit.lines.LinesActions
import com.vxmad.transport.transit.kit.lines.LinesContent
import com.vxmad.transport.transit.kit.lines.LinesUiState
import com.vxmad.transport.transit.kit.lines.StationsList
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stop.StopActions
import com.vxmad.transport.transit.kit.stop.StopContent
import com.vxmad.transport.transit.kit.stop.StopUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Clock
import kotlin.time.Instant

/** From what the server of Renfe answers to what the user sees. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1500dp")
class AlertBadgesTest {
    @get:Rule
    val compose = createComposeRule()

    private val lines = listOf("C3", "C5").map { previewRoute(it, colour = null) }
    private val atocha = previewStop(TransportMode.CERCANIAS, "Atocha")
    private val status = FeedStatus(TransportMode.CERCANIAS, previewNow, hasLastUpdateFailed = false, isStale = false)

    /** The alerts of the fake server. */
    private var alerts = ""
    private val client = GtfsRtClient {
        """{"header":{"timestamp":"${previewNow.epochSeconds}"},"entity":[$alerts]}"""
    }
    private val repository = AlertRepository(
        sources = mapOf(
            TransportMode.CERCANIAS to AlertSource { client.alerts("https://example.com", TransportMode.CERCANIAS) },
        ),
        timetable = { flowOf(LinesAndStops(lines, listOf(atocha))) },
        clock = object : Clock {
            override fun now(): Instant = previewNow
        },
        dispatcher = Dispatchers.IO,
    )

    @Test
    fun `the badge of a line appears and disappears with the feed`() {
        show { Lines() }
        compose.onNodeWithText("Línea C5").assertIsDisplayed()
        assertBadges(0)

        answer(alert("works", """{"routeId":"C5"}"""))
        assertBadges(1)
        compose.onNode(hasText("Línea C5") and hasContentDescription("1 aviso")).assertIsDisplayed()

        answer("")
        assertBadges(0)
    }

    @Test
    fun `a station with a broken lift has a badge, under a line that has none`() {
        alerts = alert("lift", """{"stopId":"Atocha"}""")
        val groups = listOf(LineStations(lines[0], listOf(atocha)))
        show { Lines(StationsList(isShown = true, groups, openLines = listOf("C3"), {}, {}, {})) }

        assertBadges(1)
        compose.onNode(hasText("Atocha") and hasContentDescription("1 aviso")).assertIsDisplayed()

        answer("")
        assertBadges(0)
    }

    @Test
    fun `a stop says its own alerts, and marks the departures of the lines that have them`() {
        alerts = listOf(alert("Ascensor averiado", """{"stopId":"Atocha"}"""), alert("Huelga", """{"routeId":"C5"}"""))
            .joinToString()
        show {
            StopContent(
                mode = TransportMode.CERCANIAS,
                state = StopUiState.Found(atocha, isFavourite = false, RefreshState.IDLE),
                departures = previewDepartures(),
                actions = StopActions({}, {}, {}, {}, {}, {}),
            )
        }

        compose.waitUntil { compose.onAllNodes(hasText("Ascensor averiado")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Huelga").assertDoesNotExist()
        val badges = compose.onAllNodes(hasContentDescription("1 aviso"))
        val departures = compose.onAllNodes(hasContentDescription("1 aviso") and hasContentDescription("Línea C5"))
        departures.assertCountEquals(badges.fetchSemanticsNodes().size)

        answer("")
        compose.waitUntil { compose.onAllNodes(hasText("Ascensor averiado")).fetchSemanticsNodes().isEmpty() }
        assertBadges(0)
    }

    private fun answer(alerts: String) {
        this.alerts = alerts
        runBlocking { repository.refresh() }
    }

    private fun assertBadges(count: Int) {
        val description = "1 aviso"
        compose.waitUntil {
            compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size == count
        }
        compose.onAllNodesWithContentDescription(description).assertCountEquals(count)
    }

    private fun alert(text: String, target: String) = """
        {"id":"$text","alert":{"activePeriod":[{"start":"${previewNow.epochSeconds}"}],"informedEntity":[$target],
        "descriptionText":{"translation":[{"text":"$text","language":"es"}]}}}
    """

    @Composable
    private fun Lines(stations: StationsList? = null) = LinesContent(
        mode = TransportMode.CERCANIAS,
        state = LinesUiState.Found(lines, status, RefreshState.IDLE),
        actions = LinesActions({}, {}, {}, {}),
        stations = stations,
    )

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        TransporteMadridTheme { ProvideActiveAlerts(repository, content) }
    }
}
