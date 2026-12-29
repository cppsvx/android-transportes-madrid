package com.vxmad.transport

import android.content.Context
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The window that the system shows before the app draws anything. */
@RunWith(RobolectricTestRunner::class)
class StartWindowTest {
    @Test
    @Config(qualifiers = "notnight")
    fun `it has the background of the light theme`() = assertBackground(0xFFF9F9FF)

    @Test
    @Config(qualifiers = "night")
    fun `it has the background of the dark theme`() = assertBackground(0xFF111318)

    private fun assertBackground(color: Long) {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_TransporteMadrid,
        )
        val background = TypedValue()
        context.theme.resolveAttribute(android.R.attr.windowBackground, background, true)

        assertEquals(color.toInt(), background.data)
        assertNotEquals("From Android 12 the system ignores a colour without a resource", 0, background.resourceId)
    }
}
