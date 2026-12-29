package com.vxmad.transport.transit.kit.alerts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.CercaniasArea
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.AlertTarget
import com.vxmad.transport.core.common.alerts.AlertText
import com.vxmad.transport.core.common.alerts.AlertsState
import com.vxmad.transport.core.common.alerts.ModeAlerts
import com.vxmad.transport.core.common.alerts.matchedWith
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.departures.previewNow
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1500dp")
class AlertsContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `an alert is under its mode, and leads to its lines and its stations`() {
        val others = ModeAlerts(TransportMode.EMT_BUS, AlertsState.LOADED, updatedAt = previewNow)
        show(others, ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, previewAlerts(), previewNow))

        val alert = compose.onNodeWithText("Los trenes circulan con demoras", substring = true)
        assertTrue(alert.getUnclippedBoundsInRoot().top > headerTop("Cercanías"))
        assertTrue(headerTop("Cercanías") > headerTop("Autobús EMT"))
        compose.onNodeWithContentDescription("Línea C9").performClick()
        compose.onNodeWithText("Madrid-Atocha Cercanías").performClick()

        assertEquals(listOf("line C9", "stop Madrid-Atocha Cercanías"), clicks)
    }

    @Test
    fun `the alerts are under their city, and those of the whole country go first`() {
        val stop = previewStop(TransportMode.CERCANIAS, "Fuengirola")
        val alerts = listOf(
            previewAlert("Ascensor", stops = listOf(stop)),
            previewAlert("Obras", lines = listOf("10T1C5")),
            previewAlert("Huelga").copy(targets = listOf(AlertTarget())),
        ).matchedWith(listOf(previewRoute("C5", null).copy(id = "10T1C5")), listOf(stop), previewNow)
        show(
            ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, alerts, previewNow),
            areasOfStops = areasOfStops(mapOf("32T1C1" to setOf(stop.id))),
        )

        val tops = listOf("Varias zonas", "Huelga", "Madrid", "Obras", "Málaga", "Ascensor")
            .map { compose.onNode(hasText(it) and !isSelectable()).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun `a city has its alerts, those that it shares and those of the whole country`() {
        showCities("Obras", "Ascensor", "Retrasos", "Huelga")
        chip("Todas").assertIsSelected()

        chip("Madrid").performClick()
        assertAlerts(shown = listOf("Obras", "Retrasos", "Huelga"), hidden = listOf("Ascensor"))

        chip("Málaga").performClick()
        assertAlerts(shown = listOf("Ascensor", "Retrasos", "Huelga"), hidden = listOf("Obras"))

        chip("Todas").performClick()
        assertAlerts(shown = listOf("Obras", "Ascensor", "Retrasos", "Huelga"), hidden = emptyList())
    }

    @Test
    fun `only the cities with alerts can be chosen, and not if there is only one`() {
        showCities("Obras", "Ascensor")
        listOf("Todas", "Madrid", "Málaga").forEach { chip(it).assertIsDisplayed() }
        chip("Valencia").assertDoesNotExist()

        cityAlerts = cityAlerts("Obras", "Huelga")
        compose.onAllNodes(isSelectable()).assertCountEquals(0)
    }

    @Test
    fun `an alert of a station of two cities is of both`() {
        val stop = previewStop(TransportMode.CERCANIAS, "La Asunción Universidad")
        val alerts = listOf(previewAlert("Ascensor", stops = listOf(stop)))
            .matchedWith(emptyList(), listOf(stop), previewNow)
        cityAlerts = AlertsUiState(
            modes = listOf(ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, alerts, previewNow)),
            areasOfStops = areasOfStops(mapOf("60T0001C4" to setOf(stop.id), "47T0001C1" to setOf(stop.id))),
        )
        compose.setContent { Content(cityAlerts) }

        listOf("Bilbao", "León").forEach {
            chip(it).performClick()
            assertAlerts(shown = listOf("Ascensor"), hidden = emptyList())
        }
    }

    @Test
    fun `the chosen city stays when its alerts end`() {
        showCities("Obras", "Ascensor")
        chip("Málaga").performClick()

        cityAlerts = cityAlerts("Obras").copy(city = cityAlerts.city)
        chip("Málaga").assertIsSelected()
        compose.onNodeWithText("No hay avisos ahora").assertIsDisplayed()
        assertAlerts(shown = emptyList(), hidden = listOf("Obras"))

        cityAlerts = cityAlerts().copy(city = cityAlerts.city)
        chip("Málaga").assertIsSelected()
        chip("Todas").performClick()
        compose.onAllNodes(isSelectable()).assertCountEquals(0)
    }

    @Test
    fun `the city that was chosen the last time is chosen from the start`() {
        cityAlerts = cityAlerts("Obras", "Ascensor").copy(city = CercaniasArea.MALAGA)
        compose.setContent { Content(cityAlerts) }

        chip("Málaga").assertIsSelected()
        assertAlerts(shown = listOf("Ascensor"), hidden = listOf("Obras"))
    }

    @Test
    fun `an alert of the whole network says it, in the language of the phone`() {
        val strike = previewAlert("").copy(
            targets = listOf(AlertTarget()),
            title = AlertText(mapOf("en" to "Strike", "es" to "Huelga")),
            description = AlertText("Hay servicios mínimos."),
            url = AlertText("https://example.com"),
        )
        val alerts = listOf(strike).matchedWith(listOf(previewRoute("C5", null)), emptyList(), previewNow)
        show(ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, alerts, previewNow))

        listOf("Toda la red", "Huelga", "Hay servicios mínimos.", "Más información").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun `without alerts it says so, and which modes are not there`() {
        show(ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, updatedAt = previewNow))

        compose.onNodeWithText("No hay avisos ahora").assertIsDisplayed()
        compose.onNodeWithText("Metro, Autobús EMT, Autobús interurbano", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Renfe Operadora", substring = true).assertDoesNotExist()
    }

    @Test
    fun `without a connection it does not say that there are no alerts`() {
        show(ModeAlerts(TransportMode.CERCANIAS, AlertsState.UNAVAILABLE))

        compose.onAllNodesWithText("No hay avisos ahora").assertCountEquals(0)
        compose.onNodeWithText("Reintentar").performClick()
        compose.onNodeWithContentDescription("Actualizar los avisos").performClick()

        assertEquals(listOf("refresh", "refresh"), clicks)
    }

    @Test
    fun `without the timetable it offers to download it`() {
        show(ModeAlerts(TransportMode.CERCANIAS, AlertsState.NO_TIMETABLE))

        compose.onNodeWithText("Reintentar").performClick()

        assertEquals(listOf("download CERCANIAS"), clicks)
    }

    @Test
    fun `without the timetable and without a connection, it says that the download waits for one`() {
        show(
            ModeAlerts(TransportMode.CERCANIAS, AlertsState.NO_TIMETABLE),
            downloads = mapOf(TransportMode.CERCANIAS to RefreshState.WAITING),
        )

        compose.onNodeWithText("en cuanto haya conexión", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Reintentar").assertDoesNotExist()
    }

    private fun headerTop(text: String) =
        compose.onNode(hasText(text) and isHeading()).getUnclippedBoundsInRoot().top

    private fun chip(text: String) = compose.onNode(hasText(text) and isSelectable())

    private fun assertAlerts(shown: List<String>, hidden: List<String>) {
        shown.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        hidden.forEach { compose.onNodeWithText(it).assertDoesNotExist() }
    }

    private var cityAlerts by mutableStateOf(cityAlerts())

    private fun showCities(vararg titles: String) {
        cityAlerts = cityAlerts(*titles)
        compose.setContent { Content(cityAlerts) }
    }

    /** "Obras" is of Madrid, "Ascensor" of Málaga, "Retrasos" of both and "Huelga" of the whole country. */
    private fun cityAlerts(vararg titles: String): AlertsUiState {
        val stop = previewStop(TransportMode.CERCANIAS, "Fuengirola")
        val lines = listOf("10T1C5", "32T1C1")
        val alerts = listOf(
            previewAlert("Obras", lines = lines.take(1)),
            previewAlert("Ascensor", stops = listOf(stop)),
            previewAlert("Retrasos", lines = lines),
            previewAlert("Huelga").copy(targets = listOf(AlertTarget())),
        ).zip(listOf("Obras", "Ascensor", "Retrasos", "Huelga")).filter { it.second in titles }.map { it.first }
            .matchedWith(lines.map { previewRoute(it.takeLast(2), null).copy(id = it) }, listOf(stop), previewNow)
        return AlertsUiState(
            modes = listOf(ModeAlerts(TransportMode.CERCANIAS, AlertsState.LOADED, alerts, previewNow)),
            areasOfStops = areasOfStops(mapOf("32T1C1" to setOf(stop.id))),
        )
    }

    private fun show(
        vararg modes: ModeAlerts,
        downloads: Map<TransportMode, RefreshState> = emptyMap(),
        areasOfStops: Map<String, Set<CercaniasArea>> = emptyMap(),
    ) = compose.setContent {
        Content(AlertsUiState(modes.toList(), downloads = downloads, areasOfStops = areasOfStops))
    }

    @Composable
    private fun Content(state: AlertsUiState) {
        TransporteMadridTheme {
            AlertsContent(
                state = state,
                actions = AlertsActions(
                    onBack = { clicks += "back" },
                    onOpenLine = { clicks += "line ${it.id}" },
                    onOpenStop = { clicks += "stop ${it.id}" },
                    onRefresh = { clicks += "refresh" },
                    onDownloadTimetable = { clicks += "download $it" },
                    onChooseCity = { cityAlerts = cityAlerts.copy(city = it) },
                ),
            )
        }
    }
}
