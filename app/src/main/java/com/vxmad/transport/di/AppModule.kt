package com.vxmad.transport.di

import com.vxmad.transport.TransportModesViewModel
import com.vxmad.transport.core.data.di.dataModule
import com.vxmad.transport.feature.bikes.di.bikesModule
import com.vxmad.transport.feature.bus.di.busModule
import com.vxmad.transport.feature.cercanias.di.cercaniasModule
import com.vxmad.transport.feature.city.di.cityModule
import com.vxmad.transport.feature.metro.di.metroModule
import com.vxmad.transport.feature.planner.di.plannerModule
import com.vxmad.transport.feature.widgets.di.widgetsModule
import com.vxmad.transport.transit.kit.di.transitKitModule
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
        metroModule,
        plannerModule,
        transitKitModule,
        widgetsModule,
    )
    viewModelOf(::TransportModesViewModel)
}
