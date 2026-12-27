package com.vxmad.transport.feature.city.fares

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FaresToday
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.network.fares.faresOfTheApp
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With the fares that the app has inside. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1700dp")
class FaresContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val sol = station("Sol", "4_12")
    private val laGranja = station("La Granja", "4_278")
    private val airport = station("Aeropuerto T-4", "4_285")
    private val clicks = mutableListOf<String>()

    private var mode by mutableStateOf(TransportMode.METRO)
    private var today = LocalDate(2026, 12, 27)
    private var origin: Stop? = null
    private var destination: Stop? = null

    @Test
    fun `a trip between two zones suggests the right ticket`() {
        origin = sol
        destination = laGranja
        show()

        compose.onNode(hasText("Desde") and hasText("Sol")).assertIsDisplayed()
        compose.onNode(hasText("Hasta") and hasText("La Granja")).assertIsDisplayed()
        // The first ones are the suggestion, over the list with all the tickets.
        assertFirstRow("Sencillo Combinado", "3,00 €")
        assertFirstRow("Combinado, 10 viajes", "10,90 €")
        compose.onNodeWithText("Además, por las estaciones del aeropuerto:").assertDoesNotExist()
    }

    @Test
    fun `a trip to the airport also needs the supplement`() {
        origin = sol
        destination = airport
        show()

        compose.onNodeWithText("Además, por las estaciones del aeropuerto:").assertIsDisplayed()
        assertFirstRow("Suplemento Aeropuerto", "3,00 €")
        assertFirstRow("Sencillo, zona A", "De 1,50 € a 2,00 €")
    }

    @Test
    fun `the stations can be chosen, and they have to be different`() {
        origin = sol
        destination = sol
        show()
        compose.onNodeWithText("Elige dos estaciones distintas").assertIsDisplayed()

        compose.onNodeWithText("Desde").performClick()
        compose.onNodeWithText("Hasta").performClick()

        assertEquals(listOf("ORIGIN", "DESTINATION"), clicks)
    }

    @Test
    fun `without stations it asks for them`() {
        show()

        compose.onNode(hasText("Desde") and hasText("Elige la estación")).assertIsDisplayed()
        compose.onNode(hasText("Hasta") and hasText("Elige la estación")).assertIsDisplayed()
    }

    @Test
    fun `each mode has its own fares, and only Metro asks for a trip`() {
        show()
        compose.onNodeWithText("Metro").assertIsSelected()

        compose.onNodeWithText("Cercanías").performClick()

        compose.onNodeWithText("Cercanías").assertIsSelected()
        compose.onNodeWithText("Desde").assertDoesNotExist()
        compose.onNodeWithText("Sencillo de Cercanías").assertIsDisplayed()
        assertFirstRow("1 o 2 zonas", "1,70 €")
        assertFirstRow("7 zonas", "5,50 €")
    }

    @Test
    fun `a price that has not started says when it does, and what is free says so`() {
        mode = TransportMode.CERCANIAS
        show()

        scrollTo("General · desde el 1 de enero de 2027")
        assertFirstRow("General · desde el 1 de enero de 2027", "20,00 €")
        scrollTo("Desde 65 años")
        assertFirstRow("Desde 65 años", "Gratis")
    }

    @Test
    fun `fares that nobody has reviewed for this year have a warning`() {
        today = LocalDate(2028, 1, 1)
        show()

        compose.onNodeWithText("Estas tarifas pueden ser antiguas", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the fares of this year have no warning`() {
        show()

        compose.onNodeWithText("Estas tarifas pueden ser antiguas", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-w400dp-h1700dp")
    fun `the fares are also in English`() {
        origin = sol
        destination = laGranja
        show()

        compose.onAllNodes(hasText("Combined single") and hasText("€3.00")).onFirst().assertIsDisplayed()
    }

    @Test
    fun `every mode links to its official pages, and says when somebody read them`() {
        val pages = mapOf(
            TransportMode.METRO to "Metro de Madrid",
            TransportMode.CERCANIAS to "Renfe: billetes de Cercanías",
            TransportMode.EMT_BUS to "Consorcio de Transportes (CRTM): sencillos y 10 viajes",
            TransportMode.INTERURBAN_BUS to "Consorcio de Transportes (CRTM): sencillos y 10 viajes",
        )
        show()
        pages.forEach { (shown, name) ->
            mode = shown
            scrollTo(name)
            compose.onNode(hasText(name) and hasText("Comprobado el 27 de diciembre de 2026")).performClick()
        }

        assertEquals(
            listOf(
                "https://www.metromadrid.es/es/viaja-en-metro/titulos-y-tarifas/tarifas",
                "https://www.renfe.com/es/es/cercanias/cercanias-madrid/tarifas/billetes",
                "https://www.crtm.es/billetes-y-tarifas/buscador/sencillos-y-10-viajes/",
                "https://www.crtm.es/billetes-y-tarifas/buscador/sencillos-y-10-viajes/",
            ),
            clicks,
        )
    }

    @Test
    @Config(qualifiers = "en-w400dp-h1700dp")
    fun `in English the link opens the page in English`() {
        show()

        scrollTo("Checked on December 27, 2026")
        compose.onNode(hasText("Metro de Madrid") and hasText("Checked on December 27, 2026")).performClick()

        assertEquals(listOf("https://www.metromadrid.es/en/viaja-en-metro/titulos-y-tarifas/tarifas"), clicks)
    }

    private fun assertFirstRow(name: String, price: String) {
        compose.onAllNodes(hasText(name) and hasText(price.replace(" €", "\u00A0€"))).onFirst().assertIsDisplayed()
    }

    private fun scrollTo(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    private fun station(name: String, id: String) = previewStop(TransportMode.METRO, name).copy(id = id)

    private fun show() {
        val fares = FaresToday(faresOfTheApp(), today)
        compose.setContent {
            TransporteMadridTheme {
                FaresContent(
                    state = faresState(mode, fares, origin, destination),
                    actions = FaresActions(
                        onSelectMode = { mode = it },
                        onChooseStation = { clicks += it.name },
                        onOpenPage = { clicks += it },
                    ),
                )
            }
        }
    }
}
