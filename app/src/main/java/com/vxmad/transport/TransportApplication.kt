package com.vxmad.transport

import android.app.Application
import androidx.work.Configuration
import com.vxmad.transport.core.data.di.EMT_PROXY_URL_PROPERTY
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.FeedWorkerFactory
import com.vxmad.transport.di.appModule
import com.vxmad.transport.di.checkDiHealth
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.context.startKoin

/**
 * The manifest removes the automatic start of WorkManager, so it starts the first time it is used,
 * with [workManagerConfiguration]. By then Koin can already create the workers.
 */
class TransportApplication :
    Application(),
    Configuration.Provider {
    private lateinit var koin: Koin

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(koin.get<FeedWorkerFactory>()).build()

    override fun onCreate() {
        super.onCreate()
        koin = startKoin {
            androidContext(this@TransportApplication)
            properties(mapOf(EMT_PROXY_URL_PROPERTY to BuildConfig.EMT_PROXY_URL))
            modules(appModule)
        }.koin
        checkDiHealth(koin)
        koin.get<FeedRefresher>().schedule()
    }
}
