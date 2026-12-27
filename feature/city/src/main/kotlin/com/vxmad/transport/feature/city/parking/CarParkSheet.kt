package com.vxmad.transport.feature.city.parking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.formatDate
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.nearby.distanceText
import kotlinx.datetime.LocalDate

/** A car park over the map or the list. It changes when the data does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CarParkSheet(nearby: NearbyCarPark, ratesFrom: LocalDate, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        CarParkSheetContent(nearby, ratesFrom)
    }
}

@Composable
internal fun CarParkSheetContent(nearby: NearbyCarPark, ratesFrom: LocalDate, modifier: Modifier = Modifier) {
    val now = nearby.now
    val carPark = now.carPark
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Text(
            text = carPark.name,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        val details = listOfNotNull(carPark.address, carPark.district, nearby.distanceMetres?.let { distanceText(it) })
        Text(details.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FreeSpacesBadge(now)
            Text(freeSpacesText(now.freeSpaces), style = MaterialTheme.typography.bodyLarge)
        }
        now.freeSpaces?.let { Note(stringResource(R.string.parking_updated, formatDateAndTime(it.at))) }
        Text(ratesSummary(carPark.rates), style = MaterialTheme.typography.bodyLarge)
        Note(stringResource(R.string.parking_rates_from, formatDate(ratesFrom)))
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@ThemePreviews
@Composable
private fun CarParkSheetPreview() {
    TransporteMadridTheme {
        Surface {
            val parking = previewParking()
            CarParkSheetContent(NearbyCarPark(parking.carParks.first(), distanceMetres = 164.0), parking.ratesFrom)
        }
    }
}
