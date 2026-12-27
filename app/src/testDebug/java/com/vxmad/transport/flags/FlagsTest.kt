package com.vxmad.transport.flags

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es")
class FlagsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val flags = newFlags()

    @Test
    fun `a flag changes at once, and stays after the app restarts`() {
        assertEquals(defaultFlags, flags.on.value)
        compose.setContent { TransporteMadridTheme { FlagsScreen(onBack = {}, flags = flags) } }

        compose.onNodeWithText("Pestaña de favoritos").assertIsOn().performClick().assertIsOff()
        assertEquals(defaultFlags - FeatureFlag.FAVOURITES_TAB, flags.on.value)
        assertEquals(defaultFlags - FeatureFlag.FAVOURITES_TAB, newFlags().on.value)

        compose.onNodeWithText("Dejar como en la versión publicada").performClick()
        assertEquals(defaultFlags, newFlags().on.value)
    }

    private fun newFlags() = SavedFeatureFlags(ApplicationProvider.getApplicationContext<Context>())
}
