package com.vxmad.transport.feature.widgets.di

import com.vxmad.transport.feature.widgets.WidgetContentLoader
import com.vxmad.transport.feature.widgets.refresh.WidgetRefresher
import com.vxmad.transport.feature.widgets.refresh.WidgetUpdater
import com.vxmad.transport.feature.widgets.refresh.WidgetWorkerFactory
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/** The home-screen widgets. The app has to add its [com.vxmad.transport.feature.widgets.StopIntents]. */
val widgetsModule = module {
    singleOf(::WidgetContentLoader)
    single { WidgetUpdater(androidContext(), loader = get(), favourites = get()) }
    single { WidgetRefresher(androidContext()) }
    single { WidgetWorkerFactory(updater = get()) }
}
