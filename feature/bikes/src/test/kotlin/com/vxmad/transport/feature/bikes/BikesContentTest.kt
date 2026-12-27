package com.vxmad.transport.feature.bikes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.bikes.BikeAvailability
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1500dp")
class BikesContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `each station says what it has, or why it cannot be used`() {
        show(previewBikes())

        listOf(
            "2 - Metro Callao" to "5 bicis · 21 anclajes libres",
            "3 - Plaza Conde Suchil" to "1 bici · 1 anclaje libre",
            "4 - Malasaña" to "13 bicis · no se pueden dejar bicis",
            "10 - Sol" to "Fuera de servicio",
            "11 - Jacinto Benavente" to "Sin datos de esta estación",
        ).forEach { (name, availability) ->
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithText(availability).assertIsDisplayed()
        }
        compose.onNodeWithText("Powered by EMT de Madrid", substring = true).assertIsDisplayed()
    }

    @Test
    fun `an area without docks does not look full`() {
        val area = BikeAvailability(bikes = 2, docks = null, canTake = true, canLeave = true)
        show(previewBikes().copy(stations = listOf(previewStation("PALACIO", area))))

        compose.onNodeWithText("2 bicis · zona sin anclajes").assertIsDisplayed()
    }

    @Test
    fun `without a connection it says so, and can try again`() {
        show(SystemBikes(BikeSystem.BICIMAD, BikesState.UNAVAILABLE))

        compose.onAllNodesWithText("Actualizado", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Reintentar").performClick()
        compose.onNodeWithContentDescription("Actualizar las estaciones").performClick()

        assertEquals(listOf("refresh", "refresh"), clicks)
    }

    @Test
    fun `the stations go in the order of their numbers`() {
        val names = listOf("10 - Sol", "2 - Metro Callao", "100 - Goya")
        val bikes = previewBikes().copy(stations = names.map { previewStation(it, availability = null) })

        assertEquals(
            listOf("2 - Metro Callao", "10 - Sol", "100 - Goya"),
            bikes.inOrder().stations.map { it.name },
        )
    }

    private fun show(bikes: SystemBikes) = compose.setContent {
        TransporteMadridTheme {
            BikesContent(
                state = BikesUiState(listOf(bikes)),
                actions = BikesActions(onBack = { clicks += "back" }, onRefresh = { clicks += "refresh" }),
            )
        }
    }
}
