package com.vxmad.transport.transit.kit.stop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stopDetails

/** What the feed says about a stop, and the [lines] that stop at it. Each one opens its screen. */
@Composable
internal fun StopInfo(stop: Stop, lines: List<Route>, onOpenRoute: (RouteRef) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        ListCell(
            title = stringResource(stop.mode.nameRes),
            subtitle = stopDetails(stop),
            leading = { ModeBadge(stop.mode) },
        )
        // Some operators do not say it, and then neither does the app.
        stop.isWheelchairAccessible?.let { Accessibility(it) }
        if (lines.isNotEmpty()) Lines(lines, onOpenRoute)
    }
}

/**
 * In one row, because an interchange can have fifty lines, and the departures are below. The number
 * says that there can be more than those that fit.
 */
@Composable
private fun Lines(lines: List<Route>, onOpenRoute: (RouteRef) -> Unit) {
    Text(
        text = pluralStringResource(R.plurals.kit_stop_lines, lines.size, lines.size),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        style = MaterialTheme.typography.bodyMedium,
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        items(lines) { line -> LineLink(line, onClick = { onOpenRoute(line.ref) }) }
    }
}

@Composable
private fun Accessibility(isAccessible: Boolean) {
    Row(
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The symbol means "accessible", so it cannot go with the opposite text.
        if (isAccessible) {
            Icon(
                painter = painterResource(R.drawable.kit_ic_accessible),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = stringResource(if (isAccessible) R.string.kit_stop_accessible else R.string.kit_stop_not_accessible),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** The sign of a line, which opens its screen. */
@Composable
internal fun LineLink(line: Route, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clickable(
                onClickLabel = stringResource(R.string.kit_line_open),
                role = Role.Button,
                onClick = onClick,
            )
            .minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        RouteBadge(line)
    }
}

@ThemePreviews
@Composable
private fun StopInfoPreview() {
    val station = previewStop(TransportMode.CERCANIAS, "Madrid-Recoletos").copy(isWheelchairAccessible = true)
    val busStop = previewStop(TransportMode.INTERURBAN_BUS, "EST. ATOCHA", "50010", "Avda de la Ciudad de Barcelona 2")
    TransporteMadridTheme {
        Surface {
            Column {
                StopInfo(station, listOf("C1", "C2", "C10").map { previewRoute(it, colour = 0x75B6E0) }, {})
                StopInfo(busStop.copy(isWheelchairAccessible = false), listOf(previewRoute("551", null)), {})
            }
        }
    }
}
