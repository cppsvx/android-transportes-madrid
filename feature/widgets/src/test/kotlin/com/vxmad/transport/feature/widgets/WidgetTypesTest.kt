package com.vxmad.transport.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetTypesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `there is a widget for each mode`() {
        assertEquals(TransportMode.entries.toSet(), widgetTypes.map { it.widget.mode }.toSet())
        assertEquals(TransportMode.entries.size, widgetTypes.size)
    }

    /** One that is only in the manifest would never be refreshed. */
    @Test
    fun `the manifest has the same widgets as the code`() {
        val update = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(context.packageName)
        val inManifest = context.packageManager.queryBroadcastReceivers(update, 0)
            .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }

        assertEquals(widgetTypes.map { ComponentName(context, it.receiver) }.toSet(), inManifest.toSet())
    }
}
