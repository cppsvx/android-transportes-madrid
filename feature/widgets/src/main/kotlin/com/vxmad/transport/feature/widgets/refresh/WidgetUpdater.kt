package com.vxmad.transport.feature.widgets.refresh

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.vxmad.transport.feature.widgets.PlacedWidget
import com.vxmad.transport.feature.widgets.WidgetContentLoader
import com.vxmad.transport.feature.widgets.placedWidgets
import com.vxmad.transport.feature.widgets.save

/** Saves what each widget has to show, and draws it. */
internal class WidgetUpdater(private val context: Context, private val loader: WidgetContentLoader) {
    suspend fun updateAll() = placedWidgets(context).forEach { update(it) }

    private suspend fun update(placed: PlacedWidget) {
        val stop = placed.widget.fixedStop ?: return
        val content = loader.load(stop)
        val id = GlanceAppWidgetManager(context).getGlanceIdBy(placed.appWidgetId)
        updateAppWidgetState(context, id) { it.save(content) }
        placed.widget.update(context, id)
    }
}
