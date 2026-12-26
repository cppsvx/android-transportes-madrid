package com.vxmad.transport.transit.kit.di

import com.vxmad.transport.transit.kit.favourites.FavouriteStopsViewModel
import com.vxmad.transport.transit.kit.route.RouteViewModel
import com.vxmad.transport.transit.kit.search.SearchViewModel
import com.vxmad.transport.transit.kit.stop.StopViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** The screens that every mode shares. */
val transitKitModule = module {
    viewModelOf(::SearchViewModel)
    viewModelOf(::FavouriteStopsViewModel)
    // The StopRef and the RouteRef are parameters.
    viewModelOf(::StopViewModel)
    viewModelOf(::RouteViewModel)
}
