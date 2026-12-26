package com.vxmad.transport.transit.kit.search

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.search.StopSearchIndex
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.previewStop
import org.junit.Assert.assertEquals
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
        compose.onNodeWithText("Powered by EMT", substring = true).assertIsDisplayed()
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
        show(SearchUiState.NoStops(isDownloading = false), actions(onDownload = { downloads++ }))

        compose.onNodeWithText("Reintentar").performClick()

        assertEquals(1, downloads)
    }

    @Test
    fun `a recent search can be repeated`() {
        val clicks = mutableListOf<String>()
        show(SearchUiState.Recents(listOf("Sol", "Atocha")), actions(onRecentClick = clicks::add))

        compose.onNodeWithText("Atocha").performClick()

        assertEquals(listOf("Atocha"), clicks)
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

        compose.onNodeWithContentDescription("Prado - Atocha, favorita").assertIsOn()
        compose.onNodeWithContentDescription("Atocha, favorita").assertIsOff()
    }

    @Test
    fun `without a map there is no button for it`() {
        show(SearchUiState.Results("sol", index.search("sol", limitPerMode = 20)))

        compose.onNodeWithContentDescription("Ver Sol en el mapa").assertDoesNotExist()
    }

    private fun show(
        state: SearchUiState,
        actions: SearchActions = actions(),
        favourites: Set<Favourite> = emptySet(),
    ) = compose.setContent {
        TransporteMadridTheme { SearchContent(state, favourites, actions) }
    }

    private fun actions(
        onRecentClick: (String) -> Unit = {},
        onDownload: () -> Unit = {},
        onOpenStop: (Stop) -> Unit = {},
        onToggleFavourite: (Stop) -> Unit = {},
    ) = SearchActions(onRecentClick, onDownload, onOpenStop, onToggleFavourite, onShowOnMap = null)
}
