package com.vxmad.transport.transit.kit.search

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.metresTo
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.transit.kit.FavouriteButton
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.alerts.AlertCount
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.nearby.distanceText
import com.vxmad.transport.transit.kit.stopDetails

/** With [near], it says how far the stop is from there. */
@Composable
internal fun StopRow(stop: Stop, near: GeoPoint?, isFavourite: Boolean, actions: SearchActions) {
    val distance = near?.let { distanceText(it.metresTo(stop.place)) }
    ListCell(
        title = stop.name,
        subtitle = listOfNotNull(stopDetails(stop), distance).joinToString(" · ").ifEmpty { null },
        leading = { ModeBadge(stop.mode) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlertCount(LocalActiveAlerts.current.about(stop.ref))
                if (actions.onShowOnMap != null) {
                    IconButton(onClick = { actions.onShowOnMap(stop) }) {
                        Icon(
                            painter = painterResource(R.drawable.kit_ic_place),
                            contentDescription = stringResource(R.string.kit_show_on_map, stop.name),
                        )
                    }
                }
                FavouriteButton(stop.name, isFavourite, onToggle = { actions.onToggleFavourite(stop) })
            }
        },
        onClick = { actions.onOpenStop(stop) },
    )
}
