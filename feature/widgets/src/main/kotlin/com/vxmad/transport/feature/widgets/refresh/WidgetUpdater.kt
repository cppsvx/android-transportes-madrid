package com.vxmad.transport.feature.widgets.refresh

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.FavouriteRepository
import com.vxmad.transport.feature.widgets.PlacedWidget
import com.vxmad.transport.feature.widgets.WidgetContentLoader
import com.vxmad.transport.feature.widgets.placedWidgets
import com.vxmad.transport.feature.widgets.save
import kotlinx.coroutines.flow.first

/** Saves what each widget has to show, and draws it. */
internal class WidgetUpdater(
    private val context: Context,
    private val loader: WidgetContentLoader,
    private val favourites: FavouriteRepository,
) {
    suspend fun updateAll() = placedWidgets(context).forEach { update(it) }

    private suspend fun update(placed: PlacedWidget) {
        val content = loader.load(firstFavourite(placed.widget.mode))
        val id = GlanceAppWidgetManager(context).getGlanceIdBy(placed.appWidgetId)
        updateAppWidgetState(context, id) { it.save(content) }
        placed.widget.update(context, id)
    }

    /** The stop that a widget shows: the first one of its mode that the user starred. */
    private suspend fun firstFavourite(mode: TransportMode): StopRef? =
        favourites.favourites.first().firstNotNullOfOrNull { it.toStopRef()?.takeIf { stop -> stop.mode == mode } }
}
