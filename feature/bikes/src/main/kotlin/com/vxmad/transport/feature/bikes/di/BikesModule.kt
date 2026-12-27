package com.vxmad.transport.feature.bikes.di

import com.vxmad.transport.feature.bikes.BikesViewModel
import com.vxmad.transport.feature.bikes.FavouriteBikesViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Bindings of the bike sharing feature. */
val bikesModule = module {
    viewModelOf(::BikesViewModel)
    viewModelOf(::FavouriteBikesViewModel)
}
