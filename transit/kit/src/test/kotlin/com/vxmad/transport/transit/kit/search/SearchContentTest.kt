package com.vxmad.transport.transit.kit.search

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.search.StopSearchIndex
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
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
    fun `a search without results says so`() {
        show(SearchUiState.Results("xyz", emptyMap()))

        compose.onNodeWithText("Ninguna parada coincide con «xyz»").assertIsDisplayed()
    }

    @Test
    fun `without stops it offers to download them`() {
        var downloads = 0
        show(SearchUiState.NoStops(isDownloading = false), onDownload = { downloads++ })

        compose.onNodeWithText("Reintentar").performClick()

        assertEquals(1, downloads)
    }

    @Test
    fun `a recent search can be repeated`() {
        val clicks = mutableListOf<String>()
        show(SearchUiState.Recents(listOf("Sol", "Atocha")), onRecentClick = clicks::add)

        compose.onNodeWithText("Atocha").performClick()

        assertEquals(listOf("Atocha"), clicks)
    }

    private fun show(state: SearchUiState, onRecentClick: (String) -> Unit = {}, onDownload: () -> Unit = {}) =
        compose.setContent {
            TransporteMadridTheme { SearchContent(state, onRecentClick, onDownload) }
        }
}
