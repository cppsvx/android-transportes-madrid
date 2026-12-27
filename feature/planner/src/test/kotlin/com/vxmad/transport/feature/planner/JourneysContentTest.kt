package com.vxmad.transport.feature.planner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.location.LocationProblem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class JourneysContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `it shows the journeys and says what is approximate`() {
        show(JourneysUiState.Found(previewItineraries()))

        compose.onNodeWithText("10:06 – 10:45").assertIsDisplayed()
        compose.onNodeWithText("39 min · 1 transbordo").assertIsDisplayed()
        compose.onNodeWithText("1 h 5 min · Sin transbordos").assertIsDisplayed()
        compose.onNodeWithText("Nadie publica los horarios de Metro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Las distancias a pie son aproximadas", substring = true).assertIsDisplayed()

        compose.onNodeWithContentDescription("Volver a buscar").performClick()
        assertEquals(listOf("again"), clicks)
    }

    @Test
    fun `it says when there is no journey`() {
        show(JourneysUiState.Found(emptyList()))

        compose.onNodeWithText("No hay ninguna ruta a esa hora", substring = true).assertIsDisplayed()
    }

    @Test
    fun `it says which modes are missing`() {
        val missing = FeedStatus(TransportMode.METRO, updatedAt = null, hasLastUpdateFailed = true, isStale = true)
        show(JourneysUiState.Found(previewItineraries()), data = DataUiState(listOf(missing), isDownloading = false))

        compose.onNodeWithText("Estas rutas no usan Metro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Descargar los datos").performClick()
        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `without timetables it offers to download them`() {
        show(JourneysUiState.NoTimetables)

        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("download"), clicks)
    }

    @Test
    fun `without the location it says how to give it`() {
        show(JourneysUiState.NotPlanned, MyPlace.Unknown(LocationProblem.DENIED, onRequest = {}))

        compose.onNodeWithText("Dar permiso en los ajustes").assertIsDisplayed()
    }

    private fun show(
        state: JourneysUiState,
        myPlace: MyPlace = MyPlace.NotNeeded,
        data: DataUiState = DataUiState(emptyList(), isDownloading = false),
    ) = compose.setContent {
        TransporteMadridTheme {
            JourneysContent(
                form = previewForm(),
                state = state,
                myPlace = myPlace,
                data = data,
                actions = JourneysActions({}, { clicks += "again" }, { clicks += "download" }),
            )
        }
    }
}
