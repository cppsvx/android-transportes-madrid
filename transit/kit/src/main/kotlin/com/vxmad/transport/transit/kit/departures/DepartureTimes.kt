package com.vxmad.transport.transit.kit.departures

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import com.vxmad.transport.core.common.LiveDeparture
import com.vxmad.transport.core.common.departures.clockTime
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.transit.kit.R
import kotlinx.datetime.LocalTime

private const val SEPARATOR = " · "

/** A departure on the clock. At least one of them is there. */
internal data class DepartureTime(
    /** The time of the timetable, if it is no longer true. */
    val struck: LocalTime?,
    /** Null if it was cancelled. */
    val actual: LocalTime?,
)

/** A delay that does not change the minute is not shown. */
internal fun LiveDeparture.toDepartureTime(): DepartureTime {
    val expected = clockTime(time, madridTimeZone)
    if (isCancelled) return DepartureTime(struck = expected, actual = null)
    val planned = scheduled?.let { clockTime(it, madridTimeZone) }
    return DepartureTime(struck = planned?.takeIf { it != expected }, actual = expected)
}

/** The times of some departures in one text: "12:40 12:43 · 13:10", with 12:40 struck through. */
@Composable
internal fun DepartureTimes(departures: List<LiveDeparture>, modifier: Modifier = Modifier) {
    val times = departures.map { it.toDepartureTime() }
    val spoken = times.map { spoken(it) }.joinToString(", ")
    val cancelled = stringResource(R.string.kit_departure_cancelled).lowercase()
    val text = buildAnnotatedString {
        times.forEachIndexed { index, time ->
            if (index > 0) append(SEPARATOR)
            time.struck?.let {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(it.toString()) }
                append(" ")
            }
            append(time.actual?.toString() ?: cancelled)
        }
    }
    Text(
        text = text,
        modifier = modifier.semantics { contentDescription = spoken },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** TalkBack does not say that a text is struck through. */
@Composable
private fun spoken(time: DepartureTime): String = when {
    time.actual == null -> stringResource(R.string.kit_departure_time_cancelled_spoken, time.struck.toString())

    time.struck != null ->
        stringResource(R.string.kit_departure_time_changed_spoken, time.actual.toString(), time.struck.toString())

    else -> time.actual.toString()
}
