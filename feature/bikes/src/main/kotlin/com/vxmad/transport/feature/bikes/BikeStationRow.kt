package com.vxmad.transport.feature.bikes

import androidx.annotation.PluralsRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.BikeAvailability
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.bikes.level
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.nearby.distanceText

/** Wide enough for two digits, so that the names start at the same place. */
private val badgeWidth = 32.dp

/**
 * A station, with how many bikes and docks it has, and how far it is if that is known. With [showSystem] it
 * also says its operator.
 */
@Composable
internal fun BikeStationRow(nearby: NearbyBikes, onClick: () -> Unit, showSystem: Boolean = false) {
    val availability = availabilityText(nearby.station.availability)
    ListCell(
        title = nearby.station.name,
        subtitle = if (showSystem) {
            "${stringResource(nearby.station.ref.system.nameRes)} · $availability"
        } else {
            availability
        },
        leading = { BikeCountBadge(nearby.station) },
        trailing = nearby.distanceMetres?.let {
            { Text(text = distanceText(it), style = MaterialTheme.typography.bodyMedium) }
        },
        onClick = onClick,
    )
}

/** The number of bikes that can be taken, for the eyes only: the text next to it says the same. */
@Composable
internal fun BikeCountBadge(station: GenericBikeStation) {
    val availability = station.availability
    val ring = station.ref.system.ring?.let { Modifier.border(ringWidth, it, MaterialTheme.shapes.small) } ?: Modifier
    ModeSurface(station.level.accent, Modifier.clearAndSetSemantics {}.then(ring)) {
        Text(
            text = if (availability?.canTake == true) availability.bikes.toString() else "–",
            modifier = Modifier
                .padding(Spacing.extraSmall)
                .widthIn(min = badgeWidth),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Such as "5 bikes · 21 free docks". */
@Composable
internal fun availabilityText(availability: BikeAvailability?): String = when {
    availability == null -> stringResource(R.string.bikes_unknown)

    !availability.isInService -> stringResource(R.string.bikes_out_of_service)

    else -> {
        val bikes = if (availability.canTake) {
            count(R.plurals.bikes_available, availability.bikes)
        } else {
            stringResource(R.string.bikes_cannot_take)
        }
        val freeDocks = availability.docks
        val docks = when {
            !availability.canLeave -> stringResource(R.string.bikes_cannot_leave)
            freeDocks == null -> stringResource(R.string.bikes_no_docks)
            else -> count(R.plurals.bikes_docks, freeDocks)
        }
        "$bikes · $docks"
    }
}

@Composable
private fun count(@PluralsRes textRes: Int, count: Int) = pluralStringResource(textRes, count, count)

/** For previews and tests. */
internal fun previewStation(name: String, availability: BikeAvailability?) = GenericBikeStation(
    ref = BikeStationRef(BikeSystem.BICIMAD, name),
    name = name,
    address = null,
    place = GeoPoint(latitude = 40.4169, longitude = -3.7035),
    availability = availability,
)

/** For previews and tests. */
internal fun previewStations() = listOf(
    previewStation("2 - Metro Callao", BikeAvailability(bikes = 5, docks = 21, canTake = true, canLeave = true)),
    previewStation("3 - Plaza Conde Suchil", BikeAvailability(bikes = 1, docks = 1, canTake = true, canLeave = true)),
    previewStation("4 - Malasaña", BikeAvailability(bikes = 13, docks = 0, canTake = true, canLeave = false)),
    previewStation("10 - Sol", BikeAvailability(bikes = 0, docks = 24, canTake = false, canLeave = false)),
    previewStation("11 - Jacinto Benavente", availability = null),
)

@ThemePreviews
@Composable
private fun BikeStationRowPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                previewStations().forEach { BikeStationRow(NearbyBikes(it, distanceMetres = 164.0), onClick = {}) }
            }
        }
    }
}
