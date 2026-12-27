package com.vxmad.transport.feature.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WidgetConfigurationActivityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `it closes if the widget is not one of the app`() {
        val intents = listOf(Intent(), WidgetConfigurationActivity.intent(context, appWidgetId = 7))
        intents.forEach { intent ->
            val activity = Robolectric.buildActivity(WidgetConfigurationActivity::class.java, intent).create().get()

            assertTrue(activity.isFinishing)
            assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        }
    }

    /** With the same one, the tap on a widget would change another. */
    @Test
    fun `each widget opens its own configuration`() {
        val first = WidgetConfigurationActivity.intent(context, appWidgetId = 1)
        val second = WidgetConfigurationActivity.intent(context, appWidgetId = 2)

        assertFalse(first.filterEquals(second))
        assertEquals(2, second.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
    }
}
