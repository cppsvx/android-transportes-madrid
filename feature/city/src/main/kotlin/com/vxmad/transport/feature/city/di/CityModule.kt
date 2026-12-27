package com.vxmad.transport.feature.city.di

import com.vxmad.transport.feature.city.fares.FaresViewModel
import com.vxmad.transport.feature.city.parking.ParkingViewModel
import com.vxmad.transport.feature.city.weather.WeatherViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Bindings of the parking, fares and weather features. */
val cityModule = module {
    viewModelOf(::ParkingViewModel)
    viewModelOf(::FaresViewModel)
    viewModelOf(::WeatherViewModel)
}
