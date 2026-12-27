package com.vxmad.transport.feature.bikes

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
import com.vxmad.transport.transit.kit.FavouriteButton
import com.vxmad.transport.transit.kit.formatDateAndTime
import com.vxmad.transport.transit.kit.nearby.distanceText
import kotlin.time.Instant

/** What there is in a station, over the map or the list. It changes when the data does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BikeStationSheet(
    nearby: NearbyBikes,
    updatedAt: Instant?,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        BikeStationSheetContent(nearby, updatedAt, isFavourite, onToggleFavourite)
    }
}

@Composable
internal fun BikeStationSheetContent(
    nearby: NearbyBikes,
    updatedAt: Instant?,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val station = nearby.station
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = station.name,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            FavouriteButton(station.name, isFavourite, onToggleFavourite)
        }
        val details = listOfNotNull(
            stringResource(station.ref.system.nameRes),
            station.address,
            nearby.distanceMetres?.let { distanceText(it) },
        )
        Text(details.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BikeCountBadge(station)
            Text(availabilityText(station.availability), style = MaterialTheme.typography.bodyLarge)
        }
        if (updatedAt != null) {
            Text(
                text = stringResource(R.string.bikes_updated, formatDateAndTime(updatedAt)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun BikeStationSheetPreview() {
    val station = previewStations().first().copy(address = "Calle Miguel Moya, 1")
    TransporteMadridTheme {
        Surface {
            BikeStationSheetContent(
                nearby = NearbyBikes(station, distanceMetres = 164.0),
                updatedAt = previewBikes().updatedAt,
                isFavourite = true,
                onToggleFavourite = {},
            )
        }
    }
}
