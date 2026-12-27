package com.vxmad.transport.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/** The widgets of the app that are on the home screen. */
internal fun placedWidgets(context: Context): List<PlacedWidget> {
    val manager = AppWidgetManager.getInstance(context)
    return widgetTypes.flatMap { type ->
        manager.getAppWidgetIds(ComponentName(context, type.receiver)).map { PlacedWidget(type.widget, it) }
    }
}
