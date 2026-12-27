package com.vxmad.transport.feature.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.vxmad.transport.core.data.settings.Settings
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.feature.widgets.refresh.WidgetRefresher
import com.vxmad.transport.feature.widgets.refresh.WidgetUpdater
import com.vxmad.transport.transit.kit.AppTheme
import com.vxmad.transport.transit.kit.search.SearchScreen
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * The search where the user chooses the stop of a widget. The launcher opens it when they add the widget or want
 * to change it. If they leave without choosing, the launcher does not add the widget, or leaves it as it was.
 */
internal class WidgetConfigurationActivity : ComponentActivity() {
    private val updater: WidgetUpdater by inject()
    private val refresher: WidgetRefresher by inject()
    private val settings: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId =
            intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(Activity.RESULT_CANCELED, resultFor(appWidgetId))

        // Any app can open this activity, so the widget can be one that is not ours.
        val placed = placedWidgets(this).find { it.appWidgetId == appWidgetId }
        if (placed == null) {
            finish()
            return
        }

        enableEdgeToEdge()
        setContent {
            val current by settings.settings.collectAsState(Settings())
            AppTheme(current.theme) {
                Scaffold { innerPadding ->
                    SearchScreen(
                        onBack = ::finish,
                        onOpenStop = { choose(placed, it.id) },
                        modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
                        mode = placed.widget.mode,
                    )
                }
            }
        }
    }

    private fun choose(placed: PlacedWidget, stopId: String) {
        lifecycleScope.launch {
            updater.chooseStop(placed, stopId)
            // With a configuration activity, Android does not tell the receiver that there is a new widget.
            refresher.start()
            setResult(Activity.RESULT_OK, resultFor(placed.appWidgetId))
            finish()
        }
    }

    private fun resultFor(appWidgetId: Int) = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

    companion object {
        /** To open it from the widget itself. */
        fun intent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetConfigurationActivity::class.java)
                // Android does not look at the extras to know if two intents are the same.
                .setData("transportemadrid://widget/$appWidgetId".toUri())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
