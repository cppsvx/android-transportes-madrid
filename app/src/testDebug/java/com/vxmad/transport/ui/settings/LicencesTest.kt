package com.vxmad.transport.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class LicencesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** The other screens do not credit them. */
    @Test
    @Config(qualifiers = "es-w400dp-h900dp")
    fun `it credits every source of data`() {
        compose.setContent { TransporteMadridTheme { LicencesScreen(onBack = {}) } }

        listOf("Renfe Operadora", "Powered by CRTM", "Bibo", "Ayuntamiento de Madrid", "Open-Meteo", "OpenStreetMap")
            .forEach { compose.onNode(hasText(it, substring = true)).performScrollTo().assertIsDisplayed() }
        // The buses and BiciMAD.
        compose.onAllNodes(hasText("Powered by EMT de Madrid", substring = true)).assertCountEquals(2)
    }

    @Test
    fun `each licence opens its text, one at a time`() {
        compose.setContent { TransporteMadridTheme { LicencesScreen(onBack = {}) } }

        listOf(
            "Apache License 2.0" to "Licensed under the Apache License, Version 2.0",
            "MapLibre Native" to "MapLibre contributors",
            "Jost*" to "SIL OPEN FONT LICENSE",
        ).forEach { (row, text) ->
            compose.onNodeWithText(row).performScrollTo().performClick()
            compose.waitUntil(timeoutMillis = 5_000) {
                compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.onNodeWithText("MapLibre contributors", substring = true).assertDoesNotExist()
    }
}
