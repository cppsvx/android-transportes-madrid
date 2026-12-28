package com.vxmad.transport.transit.kit.nearby

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.UserLocation
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.location.LocationAccess
import com.vxmad.transport.transit.kit.location.LocationPermission
import com.vxmad.transport.transit.kit.location.LocationProblem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class NearbyContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `the origin depends on the permission and on the location`() {
        val found = LocationState.Found(UserLocation(GeoPoint(40.4, -3.7), accuracyMetres = 5f))
        fun origin(
            permission: LocationPermission,
            location: LocationState?,
            wasDenied: Boolean = false,
            state: NearbyUiState = NearbyUiState.Loading,
        ) = userOrigin(LocationAccess(permission, wasDenied, request = {}), location, state)

        assertEquals(NearbyOrigin.NotAsked, origin(LocationPermission.NONE, null))
        assertEquals(
            NearbyOrigin.Unknown(LocationProblem.DENIED),
            origin(LocationPermission.NONE, null, wasDenied = true),
        )
        assertEquals(
            NearbyOrigin.Unknown(LocationProblem.DISABLED),
            origin(LocationPermission.PRECISE, LocationState.Disabled),
        )
        assertEquals(NearbyOrigin.Searching, origin(LocationPermission.PRECISE, LocationState.Searching))
        assertEquals(NearbyOrigin.User(isApproximate = false), origin(LocationPermission.PRECISE, found))
        assertEquals(NearbyOrigin.User(isApproximate = true), origin(LocationPermission.APPROXIMATE, found))
        // The list does not disappear while the location is looked for again.
        assertEquals(
            NearbyOrigin.User(isApproximate = false),
            origin(LocationPermission.PRECISE, LocationState.Searching, state = previewNearby()),
        )
    }

    @Test
    fun `each stop has its distance, and opens`() {
        show(NearbyOrigin.User(isApproximate = false))

        compose.onNodeWithText("Renfe Operadora", substring = true).assertDoesNotExist()
        compose.onNode(hasText("Cibeles") and hasText("1,2 km")).assertIsDisplayed()
        compose.onNode(hasText("Sevilla") and hasText("90 m")).performClick()

        assertEquals(listOf("stop"), clicks)
    }

    @Test
    fun `before it asks for the location, it says why, and offers the map`() {
        show(NearbyOrigin.NotAsked)

        compose.onNodeWithText("No la guarda ni la envía", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Usar mi ubicación").performClick()
        compose.onNodeWithText("Elegir un sitio en el mapa").performClick()

        assertEquals(listOf("location", "map"), clicks)
    }

    @Test
    fun `without the location there is a way to solve it, and the map`() {
        show(NearbyOrigin.Unknown(LocationProblem.DENIED))

        compose.onNodeWithText("Dar permiso en los ajustes").performClick()
        compose.onNodeWithText("Elegir un sitio en el mapa").performClick()

        assertEquals(listOf("solve DENIED", "map"), clicks)
    }

    @Test
    fun `an approximate location says that it can be wrong`() {
        show(NearbyOrigin.User(isApproximate = true))

        compose.onNodeWithText("ubicación aproximada", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Dar la ubicación precisa en los ajustes").performClick()

        assertEquals(listOf("solve DENIED"), clicks)
    }

    private fun show(origin: NearbyOrigin) = compose.setContent {
        TransporteMadridTheme {
            NearbyContent(
                origin = origin,
                state = previewNearby(),
                actions = NearbyActions(
                    onBack = {},
                    onOpenStop = { clicks += "stop" },
                    onChooseOnMap = { clicks += "map" },
                    onUseLocation = { clicks += "location" },
                    onSolve = { clicks += "solve $it" },
                    onDownload = {},
                ),
            )
        }
    }
}
