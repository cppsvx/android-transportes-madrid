package com.vxmad.transport.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.feature.widgets.refresh.WidgetRefresher
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import kotlin.time.Clock

/** How to open the app from a widget. The app gives it, because the features do not know its screens. */
fun interface StopIntents {
    fun open(stop: StopRef): Intent
}

/** The next departures from a stop of [mode]. It only draws what [refresh.WidgetUpdater] saved. */
internal class StopWidget(val mode: TransportMode) :
    GlanceAppWidget(),
    KoinComponent {
    override val sizeMode = SizeMode.Responsive(widgetSizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val clock = get<Clock>()
        val intents = get<StopIntents>()
        val configuration = WidgetConfigurationActivity.intent(
            context,
            appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id),
        )
        provideContent {
            val state = currentState<Preferences>()
            val stopId = state.stopId
            GlanceTheme(widgetColours) {
                StopWidgetLayout(
                    mode = mode,
                    hasStop = stopId != null,
                    content = state.content,
                    now = clock.now(),
                    onClick = actionStartActivity(
                        if (stopId == null) configuration else intents.open(StopRef(mode, stopId)),
                    ),
                )
            }
        }
    }
}

/** What Android calls when the user adds or removes the widgets of a type. */
internal abstract class StopWidgetReceiver(final override val glanceAppWidget: StopWidget) :
    GlanceAppWidgetReceiver(),
    KoinComponent {
    /** Also after the phone starts, and after an update of the app. */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        get<WidgetRefresher>().start()
    }

    /** The last widget of the type was removed. */
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (placedWidgets(context).isEmpty()) get<WidgetRefresher>().stop()
    }
}

internal class WidgetType(val receiver: Class<out StopWidgetReceiver>, val widget: StopWidget)

/** A widget on the home screen. */
internal class PlacedWidget(val widget: StopWidget, val appWidgetId: Int)
