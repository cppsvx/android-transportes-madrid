package com.vxmad.transport.transit.kit.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.search.StopSearchIndex
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.location.LocationAccess
import com.vxmad.transport.transit.kit.location.LocationPermission
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class SearchContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val index = StopSearchIndex(
        listOf(
            previewStop(TransportMode.METRO, "Atocha"),
            previewStop(TransportMode.METRO, "Sol"),
            previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías"),
            previewStop(TransportMode.EMT_BUS, "Prado - Atocha", code = "81"),
        ),
    )

    private val recents = listOf(
        RecentSearch("Sol", setOf(TransportMode.METRO)),
        RecentSearch("Atocha", setOf(TransportMode.METRO, TransportMode.CERCANIAS, TransportMode.EMT_BUS)),
    )

    @Test
    fun `Atocha gives stops of three modes, with their badges`() {
        show(SearchUiState.Results("Atocha", index.search("Atocha", limitPerMode = 20)))

        mapOf(
            "Atocha" to "Metro",
            "Madrid-Atocha Cercanías" to "Cercanías",
            "Prado - Atocha" to "Autobús EMT",
        ).forEach { (stop, mode) ->
            // The section header.
            compose.onNode(hasText(mode)).assertIsDisplayed()
            compose.onNodeWithText(stop).assertIsDisplayed()
            compose.onAllNodesWithContentDescription(mode).assertCountEquals(1)
        }
        compose.onNode(hasText("Sol")).assertDoesNotExist()
        compose.onNodeWithText("Parada 81").assertIsDisplayed()
        compose.onNodeWithText("Powered by", substring = true).assertDoesNotExist()
    }

    @Test
    fun `TalkBack says how many stops there are when the results change`() {
        fun results(query: String) = SearchUiState.Results(query, index.search(query, limitPerMode = 20))
        var state by mutableStateOf(results("atocha"))
        val distance = Distance(DistanceOrder.Offered, DistanceActions({}, {}, {}))
        compose.setContent { TransporteMadridTheme { SearchContent(state, emptySet(), distance, actions()) } }
        val isLive = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        compose.onNode(isLive and hasText("3 paradas")).assertIsDisplayed()

        state = results("sol")

        compose.onNode(isLive and hasText("1 parada")).assertIsDisplayed()
    }

    @Test
    fun `the search of a mode gives only its stops`() {
        show(SearchUiState.Results("Atocha", index.search("Atocha", limitPerMode = 20)).only(TransportMode.METRO))

        compose.onNodeWithText("Atocha").assertIsDisplayed()
        compose.onNodeWithText("Madrid-Atocha Cercanías").assertDoesNotExist()
        compose.onNodeWithText("Prado - Atocha").assertDoesNotExist()
    }

    @Test
    fun `a search without results says so`() {
        show(SearchUiState.Results("xyz", emptyMap()))

        compose.onNodeWithText("Ninguna parada coincide con «xyz»").assertIsDisplayed()
    }

    @Test
    fun `without stops it offers to download them`() {
        var downloads = 0
        show(SearchUiState.NoStops(RefreshState.IDLE), actions(onDownload = { downloads++ }))

        compose.onNodeWithText("Reintentar").performClick()

        assertEquals(1, downloads)
    }

    @Test
    fun `a recent search can be repeated`() {
        val clicks = mutableListOf<String>()
        show(SearchUiState.Recents(recents), actions(onRecentClick = clicks::add))

        compose.onNodeWithText("Atocha").performClick()

        assertEquals(listOf("Atocha"), clicks)
    }

    @Test
    fun `the search of a mode gives only the recent searches that find its stops`() {
        show(SearchUiState.Recents(recents).only(TransportMode.CERCANIAS))

        compose.onNodeWithText("Atocha").assertIsDisplayed()
        compose.onNodeWithText("Sol").assertDoesNotExist()
    }

    @Test
    fun `a result opens its stop, and its star is another button`() {
        val opened = mutableListOf<String>()
        val toggled = mutableListOf<String>()
        show(
            SearchUiState.Results("sol", index.search("sol", limitPerMode = 20)),
            actions(onOpenStop = { opened += it.name }, onToggleFavourite = { toggled += it.name }),
        )

        compose.onNodeWithText("Sol").performClick()
        assertEquals(listOf("Sol"), opened)

        compose.onNodeWithContentDescription("Sol, favorita").assertIsOff().performClick()
        assertEquals(listOf("Sol"), toggled)
        assertEquals(listOf("Sol"), opened)
    }

    @Test
    fun `the star of a favourite is on`() {
        show(
            SearchUiState.Results("atocha", index.search("atocha", limitPerMode = 20)),
            favourites = setOf(Favourite.of(StopRef(TransportMode.EMT_BUS, "81"))),
        )

        // The other side of the street can have the same name, so TalkBack also says the number.
        compose.onNodeWithContentDescription("Prado - Atocha, Parada 81, favorita").assertIsOn()
        compose.onNodeWithContentDescription("Atocha, favorita").assertIsOff()
    }

    @Test
    fun `without a map there is no button for it`() {
        show(SearchUiState.Results("sol", index.search("sol", limitPerMode = 20)))

        compose.onNodeWithContentDescription("Ver Sol en el mapa").assertDoesNotExist()
    }

    @Test
    fun `a finger has 48 dp for each button of a result`() {
        show(
            SearchUiState.Results("sol", index.search("sol", limitPerMode = 20)),
            SearchActions({}, {}, {}, {}, onShowOnMap = {}),
        )

        val (map, star) = listOf("Ver Sol en el mapa", "Sol, favorita").map {
            val bounds = compose.onNodeWithContentDescription(it).getBoundsInRoot()
            (bounds.left + bounds.right) / 2
        }
        // Closer than that, the area of one is over the other.
        assertTrue("${star - map} between them", star - map >= 48.dp)
    }

    @Test
    fun `with a place, each result says how far it is`() {
        val near = GeoPoint(40.4, -3.703)
        show(
            SearchUiState.Results("atocha", index.search("atocha", limitPerMode = 20, near), near),
            order = DistanceOrder.Nearest(isApproximate = false),
        )

        compose.onNodeWithText("Parada 81 · 250 m").assertIsDisplayed()
        compose.onNodeWithText("Las distancias son en línea recta").assertIsDisplayed()
    }

    @Test
    fun `without a place, the user can ask for it, and solve what fails`() {
        val results = SearchUiState.Results("sol", index.search("sol", limitPerMode = 20))
        val clicks = mutableListOf<String>()
        var order by mutableStateOf<DistanceOrder>(DistanceOrder.Offered)
        val distance = DistanceActions({ clicks += "ask" }, { clicks += it.name }, { clicks += "give up" })
        compose.setContent {
            TransporteMadridTheme { SearchContent(results, emptySet(), Distance(order, distance), actions()) }
        }

        compose.onNodeWithText("Ver primero las más cercanas").performClick()
        order = DistanceOrder.Failed(LocationProblem.DENIED)
        compose.onNodeWithText("Dar permiso en los ajustes").performClick()
        compose.onNodeWithText("Seguir sin ubicación").performClick()

        assertEquals(listOf("ask", "DENIED", "give up"), clicks)
        // The results are there all the time.
        compose.onNodeWithText("Sol").assertIsDisplayed()
    }

    @Test
    fun `a problem with the location is shown only to who asked for it`() {
        val off = LocationAccess(LocationPermission.PRECISE, wasDenied = false, request = {})
        val none = LocationAccess(LocationPermission.NONE, wasDenied = false, request = {})

        assertEquals(DistanceOrder.Offered, distanceOrder(none, null, hasAsked = false, near = null))
        assertEquals(DistanceOrder.Offered, distanceOrder(off, LocationState.Disabled, hasAsked = false, near = null))
        assertEquals(
            DistanceOrder.Failed(LocationProblem.DISABLED),
            distanceOrder(off, LocationState.Disabled, hasAsked = true, near = null),
        )
        assertEquals(DistanceOrder.Searching, distanceOrder(off, LocationState.Searching, hasAsked = true, near = null))
    }

    private fun show(
        state: SearchUiState,
        actions: SearchActions = actions(),
        favourites: Set<Favourite> = emptySet(),
        order: DistanceOrder = DistanceOrder.Offered,
    ) = compose.setContent {
        TransporteMadridTheme {
            SearchContent(state, favourites, Distance(order, DistanceActions({}, {}, {})), actions)
        }
    }

    private fun actions(
        onRecentClick: (String) -> Unit = {},
        onDownload: () -> Unit = {},
        onOpenStop: (Stop) -> Unit = {},
        onToggleFavourite: (Stop) -> Unit = {},
    ) = SearchActions(onRecentClick, onDownload, onOpenStop, onToggleFavourite, onShowOnMap = null)
}
