package com.vxmad.transport.di

import android.content.Intent
import com.vxmad.transport.CacheCleaner
import com.vxmad.transport.MainActivity
import com.vxmad.transport.MainViewModel
import com.vxmad.transport.SettingsEffects
import com.vxmad.transport.TransportModesViewModel
import com.vxmad.transport.core.data.di.dataModule
import com.vxmad.transport.core.data.feed.FeedUpdater
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.core.map.MapCache
import com.vxmad.transport.feature.bikes.di.bikesModule
import com.vxmad.transport.feature.bus.di.busModule
import com.vxmad.transport.feature.cercanias.di.cercaniasModule
import com.vxmad.transport.feature.city.di.cityModule
import com.vxmad.transport.feature.metro.di.metroModule
import com.vxmad.transport.feature.planner.di.plannerModule
import com.vxmad.transport.feature.widgets.StopIntents
import com.vxmad.transport.feature.widgets.di.widgetsModule
import com.vxmad.transport.flags.flagsModule
import com.vxmad.transport.navigation.stopLink
import com.vxmad.transport.transit.kit.di.transitKitModule
import com.vxmad.transport.ui.settings.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Root of the dependency graph: every other Koin module is included here. */
val appModule = module {
    includes(
        dataModule,
        bikesModule,
        busModule,
        cercaniasModule,
        cityModule,
        flagsModule,
        metroModule,
        plannerModule,
        transitKitModule,
        widgetsModule,
    )
    viewModelOf(::MainViewModel)
    viewModelOf(::TransportModesViewModel)
    viewModelOf(::SettingsViewModel)
    // For what must go on when the user leaves the screen.
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { SettingsEffects(androidContext(), repository = get(), refresher = get(), scope = get()) }
    single {
        val updater: FeedUpdater = get()
        val refresher: FeedRefresher = get()
        val settings: SettingsRepository = get()
        val map = MapCache(androidContext())
        CacheCleaner(
            parts = listOf({ updater.clear() }, { map.clear() }),
            downloadAgain = { refresher.restart(settings.settings.first().usesMobileData) },
            scope = get(),
        )
    }
    single<StopIntents> {
        val context = androidContext()
        StopIntents { stop ->
            Intent(context, MainActivity::class.java)
                .setData(stopLink(stop))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
