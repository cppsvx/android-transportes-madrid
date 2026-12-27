package com.vxmad.transport.feature.city.fares

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.fares.TripFares
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.feature.city.R
import kotlinx.datetime.LocalDate
import com.vxmad.transport.transit.kit.R as KitR

/** Asks for two stations, and says which tickets are for that trip. */
@Composable
internal fun FareTrip(
    trip: FareTripUi,
    day: LocalDate,
    onChoose: (FareTripEnd) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SectionHeader(stringResource(R.string.fares_trip))
        TripStation(R.string.fares_origin, trip.origin, onClick = { onChoose(FareTripEnd.ORIGIN) })
        TripStation(R.string.fares_destination, trip.destination, onClick = { onChoose(FareTripEnd.DESTINATION) })
        when {
            trip.fares != null -> Suggestion(trip.fares, day)
            trip.origin != null && trip.destination != null -> Message(R.string.fares_same_station)
        }
    }
}

@Composable
private fun TripStation(@StringRes labelRes: Int, station: Stop?, onClick: () -> Unit) {
    ListCell(
        title = station?.name ?: stringResource(R.string.fares_choose_station),
        subtitle = stringResource(labelRes),
        trailing = { Icon(painterResource(KitR.drawable.kit_ic_chevron_right), contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun Suggestion(fares: TripFares, day: LocalDate) {
    Message(R.string.fares_suggestion)
    fares.tickets.forEach { FareTicket(it, day, hasNote = false) }
    fares.supplement?.let {
        Message(R.string.fares_airport)
        FareTicket(it, day, hasNote = false)
    }
}

@Composable
private fun Message(@StringRes textRes: Int) {
    Text(
        text = stringResource(textRes),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        style = MaterialTheme.typography.titleSmall,
    )
}
