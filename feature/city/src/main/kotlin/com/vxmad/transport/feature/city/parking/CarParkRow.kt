package com.vxmad.transport.feature.city.parking

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.parking.CarParkNow
import com.vxmad.transport.core.common.parking.FreeSpaces
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import com.vxmad.transport.core.common.parking.areContradictory
import com.vxmad.transport.core.common.parking.costOf
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.feature.city.priceText
import com.vxmad.transport.transit.kit.nearby.distanceText

private const val MINUTES_PER_HOUR = 60

/** Wide enough for three digits, so that the names start at the same place. */
private val badgeWidth = 36.dp

/** A car park, with its free spaces, its price and how far it is if that is known. */
@Composable
internal fun CarParkRow(nearby: NearbyCarPark, onClick: () -> Unit) {
    val now = nearby.now
    ListCell(
        title = now.carPark.name,
        subtitle = "${freeSpacesText(now.freeSpaces)} · ${ratesSummary(now.carPark.rates)}",
        leading = { FreeSpacesBadge(now) },
        trailing = nearby.distanceMetres?.let {
            { Text(text = distanceText(it), style = MaterialTheme.typography.bodyMedium) }
        },
        onClick = onClick,
    )
}

/** The number of free spaces, for the eyes only: the text next to it says the same. */
@Composable
internal fun FreeSpacesBadge(now: CarParkNow) {
    ModeSurface(now.level.accent, Modifier.clearAndSetSemantics {}) {
        Text(
            text = now.freeSpaces?.count?.toString() ?: "–",
            modifier = Modifier
                .padding(Spacing.extraSmall)
                .widthIn(min = badgeWidth),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
internal fun freeSpacesText(freeSpaces: FreeSpaces?): String = when (val count = freeSpaces?.count) {
    null -> stringResource(R.string.parking_free_unknown)
    0 -> stringResource(R.string.parking_full)
    else -> pluralStringResource(R.plurals.parking_free, count, count)
}

/** The price of an hour, or what is known of the [rates]. */
@Composable
internal fun ratesSummary(rates: List<ParkingRate>): String {
    val hour = rates.costOf(MINUTES_PER_HOUR)
    val maximum = rates.filter { it.unit == RateUnit.TOTAL }.maxByOrNull { it.toMinute }?.price
    return when {
        rates.areContradictory() -> stringResource(R.string.parking_rates_contradictory)
        hour != null -> stringResource(R.string.parking_hour, priceText(hour))
        maximum != null -> stringResource(R.string.parking_maximum, priceText(maximum))
        else -> stringResource(R.string.parking_rates_unknown)
    }
}
