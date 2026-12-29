package com.vxmad.transport.feature.bikes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.BikeMarks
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
class BikesLayerTest {
    @get:Rule
    val compose = createComposeRule()

    private val starred = mutableListOf<BikeStationRef>()
    private lateinit var layer: PlaceLayerState

    @Test
    fun `while the bikes are read there is nothing on the map, and nothing to say`() {
        show(state = null)

        assertNull(layer.marks)
        compose.onAllNodesWithText("Ahora no se puede saber", substring = true).assertCountEquals(0)
    }

    @Test
    fun `if an operator does not answer, it says so and the stations of the others stay`() {
        show(BikesUiState(listOf(previewBikes(), SystemBikes(BikeSystem.RIVAS, BikesState.UNAVAILABLE))))

        assertEquals(previewStations().size, (layer.marks as BikeMarks).stations.size)
        compose.onNodeWithText("Ahora no se puede saber cuántas bicis hay en: BicinRivas").assertIsDisplayed()
    }

    @Test
    fun `a tap opens the station, with its star`() {
        val callao = previewStations().first()
        show(BikesUiState(listOf(previewBikes())))
        compose.onAllNodesWithText(callao.name).assertCountEquals(0)

        compose.runOnIdle { (layer.marks as BikeMarks).onClick(callao.ref) }

        compose.onNodeWithText("5 bicis · 21 anclajes libres").assertIsDisplayed()
        compose.onNodeWithContentDescription("${callao.name}, favorita").performClick()
        assertEquals(listOf(callao.ref), starred)
    }

    private fun show(state: BikesUiState?) = compose.setContent {
        TransporteMadridTheme {
            layer = bikesLayerState(state, user = null, onToggleFavourite = { starred += it })
            layer.notice()
            layer.sheet()
        }
    }
}
