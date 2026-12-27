package com.vxmad.transport.feature.city.parking

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.net.toUri
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.formatDate
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.nearby.distanceText

/** One page for every phone: the app of Google Maps opens it if it is there. */
private const val DIRECTIONS_URL = "https://www.google.com/maps/dir/?api=1&destination="

/** A car park over the map or the list. It changes when the data does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CarParkSheet(nearby: NearbyCarPark, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        CarParkSheetContent(nearby, onDirections = { context.showDirectionsTo(nearby.now.carPark.place) })
    }
}

/** In the app of maps of the phone, or in its browser. */
private fun Context.showDirectionsTo(place: GeoPoint) {
    val directions = "$DIRECTIONS_URL${place.latitude},${place.longitude}".toUri()
    try {
        startActivity(Intent(Intent.ACTION_VIEW, directions))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.parking_directions_failed, Toast.LENGTH_LONG).show()
    }
}

@Composable
internal fun CarParkSheetContent(nearby: NearbyCarPark, onDirections: () -> Unit, modifier: Modifier = Modifier) {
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
        carPark.hours?.let { Text(hoursText(it), style = MaterialTheme.typography.bodyLarge) }
        FilledTonalButton(onClick = onDirections) { Text(stringResource(R.string.parking_directions)) }
        RatesTable(carPark.rates)
        Note(stringResource(R.string.parking_rates_from, formatDate(now.ratesFrom)))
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
            val nearby = NearbyCarPark(previewParking().carParks.first(), distanceMetres = 164.0)
            CarParkSheetContent(nearby, onDirections = {})
        }
    }
}
