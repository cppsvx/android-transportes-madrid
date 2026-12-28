package com.vxmad.transport.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.Favourite
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.di.appModule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w400dp-h900dp")
class FavouritesTabTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val koin = startKoin {
        androidContext(ApplicationProvider.getApplicationContext<Context>())
        modules(appModule)
    }.koin

    @After
    fun stop() = stopKoin()

    @Test
    fun `the tab has the saved favourite stops, and opens them`() {
        // Metro has no real time, so nothing uses the network.
        val sol = StopRef(TransportMode.METRO, "sol")
        runBlocking { koin.get<FavouriteRepository>().toggle(Favourite.of(sol)) }
        val opened = mutableListOf<StopRef>()
        compose.setContent {
            TransporteMadridTheme { FavouritesScreen(onOpenStop = { opened += it }, onOpenBikeStation = {}) }
        }

        // Without its timetable, a stop has the name of its mode.
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Metro")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Metro").performClick()

        assertEquals(listOf(sol), opened)
    }
}
