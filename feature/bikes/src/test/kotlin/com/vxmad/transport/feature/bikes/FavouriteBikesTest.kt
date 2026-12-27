package com.vxmad.transport.feature.bikes

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.BikesState
import com.vxmad.transport.core.common.bikes.SystemBikes
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h1500dp")
class FavouriteBikesTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()
    private val callao = previewStations().first()
    private val sol = previewStations().single { it.name == "10 - Sol" }
    private val bibo = BikeStationRef(BikeSystem.BIBO, "1")

    @Test
    fun `the favourites are in the order of the user, with what they have now`() {
        show(favourites(sol.ref, callao.ref))

        compose.onNodeWithText("Bicis favoritas").assertIsDisplayed()
        compose.onNodeWithText("BiciMAD · Fuera de servicio").assertIsDisplayed()
        compose.onNodeWithText("BiciMAD · 5 bicis · 21 anclajes libres").assertIsDisplayed()
        compose.onNodeWithText("2 - Metro Callao").performClick()
        assertEquals(listOf("open 2 - Metro Callao"), clicks)
        assertEquals(listOf(sol, callao), favourites(sol.ref, callao.ref).map { it.station })
    }

    @Test
    fun `without favourites there is no section, and it does not use the network`() {
        val network = flow<List<SystemBikes>> { error("It used the network") }
        val favourites = runBlocking { favouriteBikes(flowOf(emptyList()), network).first() }
        assertEquals(emptyList<FavouriteBikeStation>(), favourites)

        show(favourites)

        compose.onNodeWithText("Bicis favoritas").assertDoesNotExist()
    }

    @Test
    fun `if an operator does not answer, it says which one`() {
        show(favourites(callao.ref, bibo))

        compose.onNodeWithText("2 - Metro Callao").assertIsDisplayed()
        compose.onNodeWithText("Ahora no se puede saber cuántas bicis hay en: Bibo").assertIsDisplayed()
    }

    @Test
    fun `a station that no longer exists can only lose its star`() {
        show(favourites(callao.ref.copy(id = "gone")))

        compose.onNodeWithText("Esta estación ya no existe").assertIsDisplayed()
        compose.onNodeWithContentDescription("BiciMAD, favorita").performClick()

        assertEquals(listOf("star gone"), clicks)
    }

    private fun favourites(vararg stations: BikeStationRef) = runBlocking {
        val systems = listOf(previewBikes(), SystemBikes(BikeSystem.BIBO, BikesState.UNAVAILABLE))
        favouriteBikes(flowOf(stations.toList()), flowOf(systems)).first()
    }

    private fun show(favourites: List<FavouriteBikeStation>) = compose.setContent {
        TransporteMadridTheme {
            LazyColumn {
                favouriteBikes(
                    favourites = favourites,
                    onOpenStation = { clicks += "open ${it.id}" },
                    onToggleFavourite = { clicks += "star ${it.id}" },
                )
            }
        }
    }
}
