package com.vxmad.transport.transit.kit.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.nameRes

private val minRowHeight = 48.dp

/** Opens the [LayersSheet]. */
@Composable
internal fun LayersButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Icon(painterResource(R.drawable.kit_ic_layers), stringResource(R.string.kit_map_layers))
    }
}

/** The [modes] and the [places], to add them to the map or remove them. It stays open to change several. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LayersSheet(
    modes: List<TransportMode>,
    layers: Set<TransportMode>,
    onChangeLayers: (Set<TransportMode>) -> Unit,
    places: PlacesChoice,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        LayersSheetContent(modes, layers, onChangeLayers, places)
    }
}

@Composable
private fun LayersSheetContent(
    modes: List<TransportMode>,
    layers: Set<TransportMode>,
    onChangeLayers: (Set<TransportMode>) -> Unit,
    places: PlacesChoice,
    modifier: Modifier = Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.medium)) {
        Text(
            text = stringResource(R.string.kit_map_layers),
            modifier = Modifier
                .padding(horizontal = Spacing.medium, vertical = Spacing.small)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        if (modes.isEmpty() && places.offered.isEmpty()) {
            Text(stringResource(R.string.kit_map_layers_none), Modifier.padding(horizontal = Spacing.medium))
        }
        modes.forEach { mode ->
            LayerRow(
                name = stringResource(mode.nameRes),
                isShown = mode in layers,
                onChange = { isShown -> onChangeLayers(if (isShown) layers + mode else layers - mode) },
            ) { ModeBadge(mode) }
        }
        places.offered.forEach { place ->
            LayerRow(
                name = stringResource(place.nameRes),
                isShown = place.id in places.on,
                onChange = { isShown -> places.onChange(if (isShown) places.on + place.id else places.on - place.id) },
            ) { PlaceBadge(place) }
        }
    }
}

/** As big as a [ModeBadge]. */
@Composable
private fun PlaceBadge(place: PlaceLayer) {
    ModeSurface(place.accent(), Modifier.size(width = 40.dp, height = 32.dp)) {
        Icon(painterResource(place.iconRes), contentDescription = null, Modifier.padding(Spacing.extraSmall))
    }
}

@Composable
private fun LayerRow(name: String, isShown: Boolean, onChange: (Boolean) -> Unit, badge: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isShown, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = minRowHeight)
            .padding(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The whole row is the control.
        Checkbox(checked = isShown, onCheckedChange = null)
        // Its name is next to it, and TalkBack would read it twice.
        Box(Modifier.clearAndSetSemantics {}) { badge() }
        Text(text = name, style = MaterialTheme.typography.bodyLarge)
    }
}

@ThemePreviews
@Composable
private fun LayersPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                LayersButton(onClick = {})
                LayersSheetContent(
                    modes = TransportMode.entries,
                    layers = setOf(TransportMode.METRO),
                    onChangeLayers = {},
                    places = PlacesChoice(),
                )
            }
        }
    }
}
