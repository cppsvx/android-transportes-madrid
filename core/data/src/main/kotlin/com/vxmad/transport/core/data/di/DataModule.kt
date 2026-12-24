package com.vxmad.transport.core.data.di

import com.vxmad.transport.core.data.TransportModeRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val dataModule = module {
    singleOf(::TransportModeRepository)
}
