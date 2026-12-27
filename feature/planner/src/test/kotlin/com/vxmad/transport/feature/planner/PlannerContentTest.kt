package com.vxmad.transport.feature.planner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.JourneyPreference
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class PlannerContentTest {
    @get:Rule
    val compose = createComposeRule()

    private var form by mutableStateOf(PlannerForm())
    private val clicks = mutableListOf<Any>()

    @Test
    fun `an empty form asks for the places and cannot be sent`() {
        show()

        compose.onNodeWithText("Buscar rutas").assertIsNotEnabled()
        compose.onNodeWithText("Elige de dónde sales").performClick()
        compose.onNodeWithText("Elige a dónde vas").performClick()

        assertEquals(listOf<Any>(JourneyEnd.ORIGIN, JourneyEnd.DESTINATION), clicks)
    }

    @Test
    fun `a complete form can be changed and sent`() {
        form = previewForm()
        show()

        compose.onNodeWithContentDescription("Intercambiar el origen y el destino").performClick()
        compose.onNodeWithText("Menos transbordos").performClick()
        compose.onNodeWithText("Salir ahora").performClick()
        compose.onNodeWithText("Buscar rutas").assertIsEnabled().performClick()

        assertEquals(PlaceChoice.MyLocation, form.destination)
        assertEquals(JourneyPreference.FEWER_CHANGES, form.preference)
        assertEquals(listOf<Any>(TimeChoice.LEAVE_NOW, "search"), clicks)
    }

    @Test
    fun `the option of accessible stops says which modes know them`() {
        show(accessibleModes = listOf(TransportMode.METRO, TransportMode.CERCANIAS))

        compose.onNodeWithText("Solo lo dicen: Metro, Cercanías.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Solo paradas accesibles").assertIsOff().performClick().assertIsOn()
        assertTrue(form.isStepFree)
    }

    @Test
    fun `the option of accessible stops is hidden if no mode knows them`() {
        show(accessibleModes = emptyList())
        compose.onNodeWithText("Solo paradas accesibles").assertDoesNotExist()

        // Otherwise, nobody could take it off.
        form = form.copy(isStepFree = true)
        compose.onNodeWithText("Solo paradas accesibles").performClick()
        assertFalse(form.isStepFree)
    }

    @Test
    fun `the time has its own dialog`() {
        form = previewForm()
        show()

        compose.onNodeWithContentDescription("Hora: 10:00").performClick()
        compose.onNodeWithText("Aceptar").performClick()

        compose.onNodeWithText("Aceptar").assertDoesNotExist()
        assertEquals(previewForm(), form)
    }

    @Test
    fun `it says when both places are the same`() {
        form = PlannerForm(PlaceChoice.MyLocation, PlaceChoice.MyLocation)
        show()

        compose.onNodeWithText("El origen y el destino son el mismo sitio.").assertIsDisplayed()
        compose.onNodeWithText("Buscar rutas").assertIsNotEnabled()
    }

    @Test
    fun `there are four ways to choose a place`() {
        compose.setContent {
            TransporteMadridTheme {
                ChoosePlaceContent(
                    end = JourneyEnd.ORIGIN,
                    favourites = listOf(previewStop(TransportMode.METRO, "Sol")),
                    isLocationDenied = true,
                    actions = ChoosePlaceActions(
                        onBack = {},
                        onUseLocation = { clicks += "location" },
                        onSolveLocation = { clicks += "settings" },
                        onSearchStop = { clicks += "search" },
                        onChooseOnMap = { clicks += "map" },
                        onChooseStop = { clicks += it.name },
                    ),
                )
            }
        }

        compose.onNodeWithText("Buscar una parada o estación").performClick()
        compose.onNodeWithText("Mi ubicación").performClick()
        compose.onNodeWithText("Dar permiso en los ajustes").performClick()
        compose.onNodeWithText("Sol").performClick()

        assertEquals(listOf<Any>("search", "location", "settings", "Sol"), clicks)
    }

    private fun show(accessibleModes: List<TransportMode> = emptyList()) = compose.setContent {
        TransporteMadridTheme {
            PlannerContent(
                form,
                accessibleModes,
                PlannerActions(
                    onChoosePlace = clicks::add,
                    onChooseTime = clicks::add,
                    onChange = { form = form.it() },
                    onSearch = { clicks += "search" },
                ),
            )
        }
    }
}
