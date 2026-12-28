package com.vxmad.transport.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.vxmad.transport.ModeUiState
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.vxmad.transport.feature.city.R as CityR
import com.vxmad.transport.transit.kit.R as KitR

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es")
class HomeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `every card opens its screen`() {
        val opened = mutableListOf<String>()
        compose.setContent {
            TransporteMadridTheme {
                HomeContent(
                    modes = TransportMode.entries.map(::ModeUiState),
                    onModeClick = { opened += it.name },
                    onSearchClick = {},
                    onNearbyClick = { opened += "nearby" },
                    onAlertsClick = { opened += "alerts" },
                    onBikesClick = { opened += "bikes" },
                    onParkingClick = { opened += "parking" },
                    onFaresClick = { opened += "fares" },
                    onRefresh = {},
                    onDownload = {},
                )
            }
        }

        val cards = listOf(
            "Metro" to "METRO",
            "Cercanías" to "CERCANIAS",
            "Autobús EMT" to "EMT_BUS",
            "Autobús interurbano" to "INTERURBAN_BUS",
            "Bicicletas" to "bikes",
            "Aparcamientos" to "parking",
            compose.activity.getString(KitR.string.kit_nearby) to "nearby",
            compose.activity.getString(KitR.string.kit_alerts) to "alerts",
            compose.activity.getString(CityR.string.fares_title) to "fares",
        )
        cards.forEach { (title, _) ->
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
            compose.onNodeWithText(title).performClick()
        }

        assertEquals(cards.map { it.second }, opened)
    }
}
