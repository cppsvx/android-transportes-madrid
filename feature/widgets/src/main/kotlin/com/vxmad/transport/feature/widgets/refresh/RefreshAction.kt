package com.vxmad.transport.feature.widgets.refresh

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** What the button of the widgets does. Glance creates it by its name, so it has no parameters. */
internal class RefreshAction :
    ActionCallback,
    KoinComponent {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        get<WidgetRefresher>().refreshNow()
}
