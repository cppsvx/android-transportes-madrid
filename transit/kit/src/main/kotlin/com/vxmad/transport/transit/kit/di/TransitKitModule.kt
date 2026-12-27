package com.vxmad.transport.transit.kit.di

import com.vxmad.transport.transit.kit.alerts.AlertsViewModel
import com.vxmad.transport.transit.kit.favourites.FavouriteStopsViewModel
import com.vxmad.transport.transit.kit.lines.LinesViewModel
import com.vxmad.transport.transit.kit.map.LineMapViewModel
import com.vxmad.transport.transit.kit.map.MapViewModel
import com.vxmad.transport.transit.kit.nearby.NearbyViewModel
import com.vxmad.transport.transit.kit.route.RouteViewModel
import com.vxmad.transport.transit.kit.search.SearchViewModel
import com.vxmad.transport.transit.kit.stop.StopViewModel
import com.vxmad.transport.transit.kit.timetable.TimetableViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** The screens that every mode shares. */
val transitKitModule = module {
    viewModelOf(::SearchViewModel)
    viewModelOf(::FavouriteStopsViewModel)
    viewModelOf(::MapViewModel)
    viewModelOf(::NearbyViewModel)
    viewModelOf(::AlertsViewModel)
    // The TransportMode, the StopRef, the RouteRef and the TimetableRef are parameters.
    viewModelOf(::LinesViewModel)
    viewModelOf(::StopViewModel)
    viewModelOf(::RouteViewModel)
    viewModelOf(::LineMapViewModel)
    viewModelOf(::TimetableViewModel)
}
