package com.vxmad.transport.feature.planner.journey

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import com.vxmad.transport.core.common.departures.MILESTONE_MINUTES
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.feature.planner.R
import com.vxmad.transport.feature.planner.previewTime
import com.vxmad.transport.feature.planner.wholeMinutes
import com.vxmad.transport.transit.kit.formatDay
import com.vxmad.transport.transit.kit.toClock
import kotlinx.datetime.toLocalDateTime
import kotlin.math.absoluteValue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import com.vxmad.transport.transit.kit.R as KitR

/** Up to here, the minutes that are left are easier to understand than a time. */
private const val MAX_COUNTDOWN_MINUTES = 60

/** What the user has to do about when to leave. */
internal sealed interface LeaveHint {
    /** Not soon. */
    data object Later : LeaveHint

    data class In(val minutes: Int) : LeaveHint

    data object Now : LeaveHint

    /** The time to leave has passed. */
    data object Started : LeaveHint

    data object Finished : LeaveHint
}

/** When TalkBack says it without being asked, as with the departures of a stop. */
internal val LeaveHint.isMilestone: Boolean
    get() = this == LeaveHint.Now || this == LeaveHint.In(MILESTONE_MINUTES)

/** In the minutes of the clock, as the times of the screen. */
internal fun leaveHint(start: Instant, end: Instant, now: Instant): LeaveHint {
    val minutes = (start.wholeMinutes - now.wholeMinutes).toInt()
    return when {
        now >= end -> LeaveHint.Finished

        minutes > MAX_COUNTDOWN_MINUTES -> LeaveHint.Later

        minutes > 0 -> LeaveHint.In(minutes)

        // The times are not exact to the minute, so one minute late is not too late.
        minutes >= -1 -> LeaveHint.Now

        else -> LeaveHint.Started
    }
}

@Composable
internal fun leaveText(hint: LeaveHint, start: Instant): String = when (hint) {
    LeaveHint.Later ->
        stringResource(
            R.string.planner_leave_at_time,
            formatDay(start.toLocalDateTime(madridTimeZone).date),
            start.toClock(),
        )

    is LeaveHint.In -> stringResource(R.string.planner_leave_in, hint.minutes)

    LeaveHint.Now -> stringResource(R.string.planner_leave_now_hint)

    LeaveHint.Started -> stringResource(R.string.planner_started)

    LeaveHint.Finished -> stringResource(R.string.planner_finished)
}

/** The time that is expected, under the planned one, struck through, if it is another. */
@Composable
internal fun ExpectedTime(
    planned: Instant,
    expected: Instant,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val time = expected.toClock()
    val old = planned.toClock()
    if (time == old) {
        Text(text = time, modifier = modifier, style = style)
        return
    }
    // TalkBack does not say that a text is struck through.
    val spoken = stringResource(KitR.string.kit_departure_time_changed_spoken, time, old)
    Column(modifier = modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Text(
            text = old,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textDecoration = TextDecoration.LineThrough,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(text = time, style = style)
    }
}

/** How late or early a vehicle is, such as "+5 min". On time, it says so. */
@Composable
internal fun DelayBadge(planned: Instant, expected: Instant, modifier: Modifier = Modifier) {
    val minutes = (expected.wholeMinutes - planned.wholeMinutes).toInt()
    val count = minutes.absoluteValue
    val text = when {
        minutes > 0 -> stringResource(R.string.planner_delay, count)
        minutes < 0 -> stringResource(R.string.planner_early, count)
        else -> stringResource(R.string.planner_on_time)
    }
    val spoken = when {
        minutes > 0 -> pluralStringResource(R.plurals.planner_delay_spoken, count, count)
        minutes < 0 -> pluralStringResource(R.plurals.planner_early_spoken, count, count)
        else -> text
    }
    val colours = MaterialTheme.colorScheme
    Badge(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        containerColor = if (minutes == 0) colours.secondaryContainer else colours.error,
        contentColor = if (minutes == 0) colours.onSecondaryContainer else colours.onError,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(Spacing.extraSmall),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@ThemePreviews
@Composable
private fun JourneyTimesPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                listOf(0, 1, -1).forEach {
                    ExpectedTime(previewTime, previewTime + it.minutes)
                    DelayBadge(previewTime, previewTime + it.minutes)
                }
            }
        }
    }
}
