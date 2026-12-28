package com.vxmad.transport.transit.kit.favourites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.FavouriteButton
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.alerts.AlertCount
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.departures.DepartureRow
import com.vxmad.transport.transit.kit.departures.DeparturesUiState
import com.vxmad.transport.transit.kit.departures.departuresPeriod
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.stopDetails

/** The rest are in the screen of the stop. */
private const val MAX_LINES = 3

internal class FavouriteStopsActions(
    val onOpenStop: (StopRef) -> Unit,
    val onToggleFavourite: (StopRef) -> Unit,
    /** Receives all the favourite stops. */
    val onReorder: (List<StopRef>) -> Unit,
    val onRefresh: () -> Unit,
)

/** A favourite stop and the lines that leave first. [onReorder] receives the new order of the keys. */
@Composable
internal fun FavouriteStopCard(
    favourite: FavouriteStop,
    reorder: ReorderState,
    actions: FavouriteStopsActions,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDragged = reorder.draggedKey == favourite.key
    val moves = possibleMoves(favourite.key, reorder, onReorder)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = with(MaterialTheme.colorScheme) { if (isDragged) surfaceContainerHigh else surface },
        shadowElevation = if (isDragged) Spacing.small else 0.dp,
    ) {
        Column(
            modifier = Modifier
                .clickable(role = Role.Button) { actions.onOpenStop(favourite.ref) }
                .semantics {
                    customActions = moves.map { move ->
                        CustomAccessibilityAction(move.label) {
                            move.perform()
                            true
                        }
                    }
                }
                .padding(vertical = Spacing.small),
        ) {
            CardHeader(favourite, onRemove = { actions.onToggleFavourite(favourite.ref) }) { name ->
                if (moves.isNotEmpty()) MoveHandle(favourite.key, name, moves, reorder, onReorder)
            }
            if (favourite.stop.value != null) favourite.departures?.let { NextDepartures(favourite, it) }
        }
    }
}

@Composable
private fun CardHeader(favourite: FavouriteStop, onRemove: () -> Unit, handle: @Composable (name: String) -> Unit) {
    val stop = favourite.stop.value
    val isMissing = stop == null && favourite.stop.status.updatedAt != null
    val name = stop?.name ?: stringResource(favourite.ref.mode.nameRes)
    val details = when {
        stop != null -> stopDetails(stop)
        isMissing -> stringResource(R.string.kit_stop_not_found)
        else -> stringResource(R.string.kit_favourite_no_timetable)
    }
    Row(
        modifier = Modifier.padding(start = Spacing.medium, end = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeBadge(favourite.ref.mode)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, style = MaterialTheme.typography.titleMedium)
            if (details != null) {
                Text(
                    text = details,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        AlertCount(LocalActiveAlerts.current.about(favourite.ref))
        // The screen of a stop that disappeared has no star, so it is removed from here.
        if (isMissing) FavouriteButton(name, isFavourite = true, onToggle = onRemove)
        handle(name)
    }
}

@Composable
private fun NextDepartures(favourite: FavouriteStop, departures: DeparturesUiState) {
    val lines = departures.board.lines(favourite.directionId).take(MAX_LINES)
    if (lines.isEmpty()) {
        val hours = departuresPeriod.inWholeHours.toInt()
        Text(
            text = if (departures.timetable.hasTimetable) {
                pluralStringResource(R.plurals.kit_departures_none, hours, hours)
            } else {
                stringResource(R.string.kit_timetable_unpublished_short)
            },
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else if (favourite.ref.mode == TransportMode.INTERURBAN_BUS) {
        // The screen of the stop says why, with MixedDaysNote.
        Text(
            text = stringResource(R.string.kit_timetable_unconfirmed),
            modifier = Modifier.padding(horizontal = Spacing.medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    lines.forEach { line ->
        val alerts = line.route?.let { LocalActiveAlerts.current.about(it.ref, favourite.ref) }.orEmpty()
        DepartureRow(favourite.ref.mode, line, departures.now, alerts = alerts)
    }
}

/** It can be dragged. A tap opens a menu with the [moves], for those who cannot drag. */
@Composable
private fun MoveHandle(
    key: String,
    name: String,
    moves: List<Move>,
    reorder: ReorderState,
    onReorder: (List<String>) -> Unit,
) {
    val currentOnReorder by rememberUpdatedState(onReorder)
    var isMenuOpen by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(48.dp)
            .testTag(dragHandleTag(key))
            .clickable(role = Role.Button) { isMenuOpen = true }
            .pointerInput(key, reorder) {
                val drop = {
                    reorder.endDrag()
                    currentOnReorder(reorder.order)
                }
                detectVerticalDragGestures(
                    onDragStart = { reorder.startDrag(key) },
                    onDragEnd = drop,
                    onDragCancel = drop,
                ) { change, distance ->
                    change.consume()
                    reorder.dragBy(distance)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.kit_ic_drag),
            contentDescription = stringResource(R.string.kit_favourite_move, name),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            moves.forEach { move ->
                DropdownMenuItem(
                    text = { Text(move.label) },
                    onClick = {
                        isMenuOpen = false
                        move.perform()
                    },
                )
            }
        }
    }
}

internal fun dragHandleTag(key: String) = "drag $key"

/** A change of place without dragging. */
private class Move(val label: String, val perform: () -> Unit)

/** The first one cannot go up, and the last one cannot go down. */
@Composable
private fun possibleMoves(key: String, reorder: ReorderState, onReorder: (List<String>) -> Unit): List<Move> =
    listOf(R.string.kit_favourite_move_up to -1, R.string.kit_favourite_move_down to 1)
        .mapNotNull { (labelRes, places) ->
            val order = reorder.orderAfterMoving(key, places) ?: return@mapNotNull null
            Move(stringResource(labelRes)) { onReorder(order) }
        }
