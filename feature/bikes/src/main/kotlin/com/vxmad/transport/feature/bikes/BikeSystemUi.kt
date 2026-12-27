package com.vxmad.transport.feature.bikes

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.transit.kit.AttributionLinks
import com.vxmad.transport.transit.kit.R as KitR

@get:StringRes
internal val BikeSystem.nameRes: Int
    get() = when (this) {
        BikeSystem.BICIMAD -> R.string.bikes_bicimad
    }

/** Credits the operators of [systems], as [com.vxmad.transport.transit.kit.DataAttribution]. */
@Composable
internal fun BikesAttribution(systems: List<BikeSystem>) {
    AttributionLinks(
        systems.map {
            when (it) {
                BikeSystem.BICIMAD -> stringResource(KitR.string.kit_attribution_emt) to "https://www.bicimad.com"
            }
        },
    )
}
