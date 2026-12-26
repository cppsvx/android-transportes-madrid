package com.vxmad.transport.transit.kit.map

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R

private val progressSize = 24.dp

/** Takes the map to where the user is. */
@Composable
internal fun MyLocationButton(isSearching: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        if (isSearching) {
            val searching = stringResource(R.string.kit_location_searching)
            CircularProgressIndicator(Modifier.size(progressSize).semantics { contentDescription = searching })
        } else {
            Icon(painterResource(R.drawable.kit_ic_my_location), stringResource(R.string.kit_map_my_location))
        }
    }
}

@ThemePreviews
@Composable
private fun MyLocationButtonPreview() {
    TransporteMadridTheme {
        Row {
            MyLocationButton(isSearching = false, onClick = {})
            MyLocationButton(isSearching = true, onClick = {})
        }
    }
}
