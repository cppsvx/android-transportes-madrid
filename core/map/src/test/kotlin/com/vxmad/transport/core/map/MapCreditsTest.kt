package com.vxmad.transport.core.map

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class MapCreditsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = "es-notnight")
    fun `the light map credits its authors`() = assertCredits("OpenFreeMap © OpenMapTiles Datos de OpenStreetMap")

    @Test
    @Config(qualifiers = "en-night")
    fun `the dark map credits its authors`() = assertCredits("OpenFreeMap © OpenMapTiles Data from OpenStreetMap")

    private fun assertCredits(text: String) {
        compose.setContent { TransporteMadridTheme { MapCredits() } }
        compose.onNodeWithText(text).assertIsDisplayed()
    }
}
