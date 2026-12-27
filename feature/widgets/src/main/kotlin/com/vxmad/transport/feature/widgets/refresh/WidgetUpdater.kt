package com.vxmad.transport.feature.widgets.refresh

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.feature.widgets.PlacedWidget
import com.vxmad.transport.feature.widgets.WidgetContentLoader
import com.vxmad.transport.feature.widgets.chooseStop
import com.vxmad.transport.feature.widgets.placedWidgets
import com.vxmad.transport.feature.widgets.save
import com.vxmad.transport.feature.widgets.stopId

/** Saves what each widget has to show, and draws it. */
internal class WidgetUpdater(private val context: Context, private val loader: WidgetContentLoader) {
    private val manager by lazy { GlanceAppWidgetManager(context) }

    suspend fun updateAll() = placedWidgets(context).forEach { update(it) }

    /** Its departures arrive with the next refresh. */
    suspend fun chooseStop(placed: PlacedWidget, stopId: String) {
        val id = manager.getGlanceIdBy(placed.appWidgetId)
        updateAppWidgetState(context, id) { it.chooseStop(stopId) }
        placed.widget.update(context, id)
    }

    private suspend fun update(placed: PlacedWidget) {
        val id = manager.getGlanceIdBy(placed.appWidgetId)
        val stopId = getAppWidgetState(context, PreferencesGlanceStateDefinition, id).stopId ?: return
        val content = loader.load(StopRef(placed.widget.mode, stopId))
        updateAppWidgetState(context, id) { it.save(content) }
        placed.widget.update(context, id)
    }
}
