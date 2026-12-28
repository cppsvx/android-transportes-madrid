package com.vxmad.transport.transit.kit.lines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.area
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.RouteBadge
import com.vxmad.transport.transit.kit.alerts.AlertCount
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.alerts.alertCountOrNull
import com.vxmad.transport.transit.kit.areaSections
import com.vxmad.transport.transit.kit.displayName
import com.vxmad.transport.transit.kit.eachLineOnce
import com.vxmad.transport.transit.kit.lineKey
import com.vxmad.transport.transit.kit.previewRoute
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.stopDetails

private const val HALF_TURN = 180f

/** The [stations] of a line, by name. */
internal data class LineStations(val line: Route, val stations: List<Stop>)

/**
 * The stations under each of their lines, so one with several lines is there several times.
 * [stopsOfRoutes] has the ids of the stops by the id of the route.
 */
internal fun stationsByLine(
    routes: List<Route>,
    stations: List<Stop>,
    stopsOfRoutes: Map<String, Set<String>>,
): List<LineStations> {
    val routesByLine = routes.groupBy { it.lineKey }
    return routes.eachLineOnce().map { line ->
        val ids = routesByLine.getValue(line.lineKey).flatMap { stopsOfRoutes[it.id].orEmpty() }.toSet()
        LineStations(line, stations.filter { it.id in ids })
    }.filter { it.stations.isNotEmpty() }
}

/** The second list of a mode, next to that of its lines. [groups] is null while they are read. */
internal class StationsList(
    val isShown: Boolean,
    val groups: List<LineStations>?,
    /** The ids of the lines whose stations are visible. */
    val openLines: List<String>,
    val onShow: (Boolean) -> Unit,
    val onToggleLine: (id: String) -> Unit,
    val onOpenStop: (StopRef) -> Unit,
)

internal fun LazyListScope.stationGroups(list: StationsList) {
    if (list.groups == null) item { LoadingState() }
    areaSections(list.groups.orEmpty(), areaOf = { it.line.ref.area }) { groups ->
        groups.forEach { stationGroup(it, list) }
    }
}

private fun LazyListScope.stationGroup(group: LineStations, list: StationsList) {
    val id = group.line.id
    val isOpen = id in list.openLines
    item(key = "line $id") { LineHeader(group, isOpen, onToggle = { list.onToggleLine(id) }) }
    if (isOpen) {
        items(group.stations, key = { "$id ${it.id}" }) { station ->
            ListCell(
                title = station.name,
                subtitle = stopDetails(station),
                trailing = alertCountOrNull(LocalActiveAlerts.current.about(station.ref)),
                onClick = { list.onOpenStop(station.ref) },
            )
        }
    }
}

@Composable
private fun LineHeader(group: LineStations, isOpen: Boolean, onToggle: () -> Unit) {
    ListCell(
        title = stringResource(R.string.kit_line, group.line.displayName),
        // With these actions, TalkBack says if the line is open.
        modifier = Modifier.semantics {
            val toggle = {
                onToggle()
                true
            }
            if (isOpen) collapse(action = toggle) else expand(action = toggle)
        },
        subtitle = pluralStringResource(R.plurals.kit_line_stops, group.stations.size, group.stations.size),
        leading = { RouteBadge(group.line) },
        trailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlertCount(LocalActiveAlerts.current.about(group.line.ref))
                Icon(
                    painter = painterResource(R.drawable.kit_ic_expand),
                    contentDescription = null,
                    modifier = Modifier.rotate(if (isOpen) HALF_TURN else 0f),
                )
            }
        },
        onClick = onToggle,
    )
}

/** For previews and tests. */
internal fun previewLineStations(): List<LineStations> {
    val aranjuez = previewStop(TransportMode.CERCANIAS, "Aranjuez")
    val atocha = previewStop(TransportMode.CERCANIAS, "Madrid-Atocha Cercanías")
    return listOf(
        LineStations(previewRoute("C3", colour = 0x952585), listOf(aranjuez, atocha)),
        LineStations(previewRoute("C5", colour = 0xFECB00), listOf(atocha)),
    )
}

@ThemePreviews
@Composable
private fun StationGroupsPreview() {
    TransporteMadridTheme {
        Surface {
            LazyColumn {
                stationGroups(StationsList(true, previewLineStations(), listOf("C3"), {}, {}, {}))
            }
        }
    }
}
