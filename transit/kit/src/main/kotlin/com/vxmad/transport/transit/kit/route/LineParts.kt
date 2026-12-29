package com.vxmad.transport.transit.kit.route

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.lines.DayTimetable
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.designsystem.component.ChipFlow
import com.vxmad.transport.core.designsystem.component.ChipRow
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.accent
import com.vxmad.transport.transit.kit.alerts.AlertCount
import com.vxmad.transport.transit.kit.alerts.LocalActiveAlerts
import com.vxmad.transport.transit.kit.stopDetails

/** With more, the stops would be too far down, so they go in one row. */
private const val MAX_VISIBLE_BRANCHES = 3

private val trackCentre = 28.dp
private val trackWidth = 6.dp
private val stopRadius = 7.dp
private val outlineWidth = 1.dp

@get:StringRes
internal val DayType.nameRes: Int
    get() = when (this) {
        DayType.WEEKDAY -> R.string.kit_day_weekday
        DayType.SATURDAY -> R.string.kit_day_saturday
        DayType.SUNDAY -> R.string.kit_day_sunday
    }

/** The first and last departures of a direction, and how often there is one. */
@Composable
internal fun LineHours(direction: DirectionUi, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        SectionHeader(stringResource(R.string.kit_line_hours_from, direction.mainStop.name))
        direction.hours.forEach { (type, timetable) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.medium, vertical = Spacing.extraSmall)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(text = stringResource(type.nameRes), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = hoursText(timetable),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun hoursText(timetable: DayTimetable): String {
    val first = timetable.first?.clockTime
    val last = timetable.last?.clockTime
    val interval = timetable.middayInterval?.let {
        stringResource(R.string.kit_line_interval, it.inWholeMinutes.toInt())
    }
    return when {
        first == null || last == null -> stringResource(R.string.kit_line_no_service)

        timetable.departures.size == 1 -> stringResource(R.string.kit_line_one_departure, first.toString())

        else -> {
            val hours = stringResource(R.string.kit_line_hours, first.toString(), last.toString())
            listOfNotNull(hours, interval).joinToString(" · ")
        }
    }
}

/** Chooses one of the ways of the line. */
@Composable
internal fun BranchChoice(branches: List<BranchUi>, selected: BranchUi, onChoose: (index: Int) -> Unit) {
    val labels = branches.map { branchName(it) }
    val selectedIndex = branches.indexOf(selected)
    Column {
        SectionHeader(stringResource(R.string.kit_line_branches))
        if (branches.size > MAX_VISIBLE_BRANCHES) {
            ChipRow(labels, selectedIndex, onChoose)
        } else {
            ChipFlow(labels, selectedIndex, onChoose)
        }
    }
}

@Composable
internal fun branchName(branch: BranchUi): String {
    val first = branch.stops.first().name
    val last = branch.stops.last().name
    val ends = branch.via?.let { stringResource(R.string.kit_line_ends_via, first, last, it) }
        ?: stringResource(R.string.kit_line_ends, first, last)
    val stopCode = branch.stopCode?.let { stringResource(R.string.kit_stop_code, it) }
    return listOfNotNull(ends, stopCode).joinToString(" · ")
}

/** [origin] is one of [originsOf]. */
@Composable
internal fun directionName(destination: String, origin: String?): String =
    origin?.let { stringResource(R.string.kit_direction_from, destination, it) }
        ?: stringResource(R.string.kit_direction_to, destination)

/**
 * A stop, joined to the ones before and after it by a stripe with the colour of the line. Without
 * [onOpenTimetable] there is no button for its timetable.
 */
@Composable
internal fun LineStopRow(
    stop: Stop,
    route: Route,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onOpenTimetable: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val track = Track(
        colour = route.accent.container,
        outline = MaterialTheme.colorScheme.outline,
        stopColour = MaterialTheme.colorScheme.surface,
        isFirst = isFirst,
        isLast = isLast,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind { draw(track) }
            .heightIn(min = 56.dp)
            .padding(start = trackCentre * 2, end = Spacing.medium, top = Spacing.small, bottom = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stop.name, style = MaterialTheme.typography.bodyLarge)
            stopDetails(stop)?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        AlertCount(LocalActiveAlerts.current.about(stop.ref))
        if (onOpenTimetable != null) {
            IconButton(onClick = onOpenTimetable) {
                Icon(
                    painter = painterResource(R.drawable.kit_ic_schedule),
                    contentDescription = stringResource(R.string.kit_timetable_open, stop.name),
                )
            }
        }
    }
}

private class Track(
    val colour: Color,
    val outline: Color,
    val stopColour: Color,
    val isFirst: Boolean,
    val isLast: Boolean,
)

/** The outline shows the stripe if its colour is like the background. */
private fun DrawScope.draw(track: Track) {
    val middle = Offset(trackCentre.toPx(), size.height / 2)
    val start = if (track.isFirst) middle else middle.copy(y = 0f)
    val end = if (track.isLast) middle else middle.copy(y = size.height)
    fun stripe(colour: Color, width: Dp) = drawLine(colour, start, end, strokeWidth = width.toPx())
    stripe(track.outline, trackWidth + outlineWidth * 2)
    stripe(track.colour, trackWidth)
    drawCircle(track.outline, radius = (stopRadius + outlineWidth).toPx(), center = middle)
    drawCircle(track.stopColour, radius = stopRadius.toPx(), center = middle)
}
