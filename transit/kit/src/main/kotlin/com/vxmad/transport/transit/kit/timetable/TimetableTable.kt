package com.vxmad.transport.transit.kit.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.formatDay

private val hourWidth = 32.sp
private val minuteWidth = 28.sp

/** Which day the table is from, and what its letters mean. */
@Composable
internal fun TableNotes(table: DayTable) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
    ) {
        Note(stringResource(R.string.kit_timetable_example, formatDay(table.day)))
        if (table.marks.isNotEmpty()) {
            Note(stringResource(R.string.kit_timetable_no_mark, table.usualDestination.orEmpty()))
            table.marks.forEach {
                Note(stringResource(R.string.kit_timetable_mark, it.letter.toString(), it.destination))
            }
        }
    }
}

/**
 * The feed of the interurban buses runs in many lines the trips of a Sunday or a Saturday on the other
 * days too, and nothing in it says which ones are wrong. So the user has to know.
 */
@Composable
internal fun MixedDaysNote(mode: TransportMode) {
    if (mode == TransportMode.INTERURBAN_BUS) {
        Note(
            text = stringResource(R.string.kit_timetable_mixed_days),
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        )
    }
}

/**
 * EMT gives a whole night to the day when it starts: the 00:30 of Saturday is already on Sunday. The
 * interurban buses give each trip to its own day, so they need no note.
 */
@Composable
internal fun NightNote(route: Route) {
    if (route.isNight && route.mode == TransportMode.EMT_BUS) {
        Note(
            text = stringResource(R.string.kit_timetable_night),
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        )
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** An hour and its minutes. TalkBack reads whole times, with the destination of those that have a letter. */
@Composable
internal fun HourOfTable(row: HourRow) {
    val spoken = row.departures.map { departure ->
        val time = departure.time.toString()
        departure.mark?.let { stringResource(R.string.kit_timetable_time_to, time, it.destination) } ?: time
    }.joinToString()
    Column(modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.medium, vertical = Spacing.small),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Text(
                text = twoDigits(row.hour),
                modifier = Modifier.widthIn(min = hourWidth.scaled()),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                row.departures.forEach { departure ->
                    Text(
                        text = twoDigits(departure.time.minute) + (departure.mark?.letter ?: ""),
                        modifier = Modifier.widthIn(min = minuteWidth.scaled()),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
        HorizontalDivider()
    }
}

/** It grows with the size of the text, so that the columns are straight with any size. */
@Composable
private fun TextUnit.scaled(): Dp = with(LocalDensity.current) { toDp() }

private fun twoDigits(number: Int) = number.toString().padStart(2, '0')
