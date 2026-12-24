package com.vxmad.transport

import android.app.Application
import com.vxmad.transport.di.appModule
import com.vxmad.transport.di.checkDiHealth
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class TransportApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val koinApplication = startKoin {
            androidContext(this@TransportApplication)
            modules(appModule)
        }
        checkDiHealth(koinApplication.koin)
    }
}
