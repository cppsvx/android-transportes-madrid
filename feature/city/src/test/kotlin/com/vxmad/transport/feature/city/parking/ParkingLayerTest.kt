package com.vxmad.transport.feature.city.parking

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.parking.FreeSpacesState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.CarParkMarks
import com.vxmad.transport.transit.kit.map.PlaceLayerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class ParkingLayerTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()
    private lateinit var layer: PlaceLayerState

    @Test
    fun `while the car parks are read there is nothing on the map, and nothing to say`() {
        show(state = null)

        assertNull(layer.marks)
        compose.onAllNodesWithText("Ahora no se pueden saber", substring = true).assertCountEquals(0)
    }

    @Test
    fun `without the free spaces the car parks are still there, and it can try again`() {
        val offline = previewParking().let { parking ->
            parking.copy(
                carParks = parking.carParks.map { it.copy(freeSpaces = null) },
                freeSpaces = FreeSpacesState.UNAVAILABLE,
            )
        }
        show(ParkingUiState(offline))

        assertEquals(offline.carParks, (layer.marks as CarParkMarks).carParks)
        compose.onNodeWithText("Ahora no se pueden saber las plazas libres").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("refresh"), clicks)
    }

    @Test
    fun `a tap opens the car park, and asks for its newest rates`() {
        val olavide = previewParking().carParks.first { it.carPark.name == "Olavide" }
        show(ParkingUiState(previewParking()))
        compose.onAllNodesWithText("Olavide").assertCountEquals(0)

        compose.runOnIdle { (layer.marks as CarParkMarks).onClick(olavide.carPark.id) }

        compose.onNodeWithText("Olavide").assertIsDisplayed()
        compose.onNodeWithText("1 plaza libre").assertIsDisplayed()
        assertEquals(listOf("details ${olavide.carPark.id}"), clicks)
    }

    private fun show(state: ParkingUiState?) = compose.setContent {
        TransporteMadridTheme {
            layer = parkingLayerState(
                state = state,
                user = null,
                onRefresh = { clicks += "refresh" },
                onRefreshDetails = { clicks += "details $it" },
            )
            layer.notice()
            layer.sheet()
        }
    }
}
