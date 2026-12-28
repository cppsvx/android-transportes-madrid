package com.vxmad.transport.transit.kit.alerts

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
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
            .map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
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

    private fun show(
        vararg modes: ModeAlerts,
        downloads: Map<TransportMode, RefreshState> = emptyMap(),
        areasOfStops: Map<String, CercaniasArea> = emptyMap(),
    ) = compose.setContent {
        TransporteMadridTheme {
            AlertsContent(
                state = AlertsUiState(modes.toList(), downloads = downloads, areasOfStops = areasOfStops),
                actions = AlertsActions(
                    onBack = { clicks += "back" },
                    onOpenLine = { clicks += "line ${it.id}" },
                    onOpenStop = { clicks += "stop ${it.id}" },
                    onRefresh = { clicks += "refresh" },
                    onDownloadTimetable = { clicks += "download $it" },
                ),
            )
        }
    }
}
