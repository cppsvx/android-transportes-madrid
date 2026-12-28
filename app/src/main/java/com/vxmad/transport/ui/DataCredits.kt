package com.vxmad.transport.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.R
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.map.MapCredits
import com.vxmad.transport.feature.bikes.BikesAttribution
import com.vxmad.transport.feature.city.parking.ParkingAttribution
import com.vxmad.transport.feature.city.weather.WeatherAttribution
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.feature.bikes.R as BikesR
import com.vxmad.transport.feature.city.R as CityR

/**
 * Who publishes all the data of the app, with links to their pages. The screens with that data do not credit them,
 * except the maps, which have the credits of their background. A new source has to be added here.
 */
@Composable
fun DataCredits(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        SectionHeader(stringResource(R.string.home_timetables))
        DataAttribution(TransportMode.entries)
        SectionHeader(stringResource(BikesR.string.bikes_title))
        BikesAttribution()
        SectionHeader(stringResource(CityR.string.parking_title))
        ParkingAttribution()
        SectionHeader(stringResource(CityR.string.weather_title))
        WeatherAttribution()
        SectionHeader(stringResource(R.string.tab_map))
        MapCredits(Modifier.padding(horizontal = Spacing.small, vertical = Spacing.medium))
    }
}

@ThemePreviews
@Composable
private fun DataCreditsPreview() {
    TransporteMadridTheme {
        Surface { DataCredits() }
    }
}
