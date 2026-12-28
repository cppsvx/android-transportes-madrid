package com.vxmad.transport.transit.kit.departures

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.departures.LineDepartures
import com.vxmad.transport.core.common.departures.countdown
import com.vxmad.transport.core.common.departures.isMilestone
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.spokenName
import kotlin.time.Instant

/**
 * TalkBack says by itself that [line], the first one to leave, is about to: only at the milestones of
 * [isMilestone], because each minute would be a phone that never stops talking. Nobody sees it.
 *
 * It is not the row of the line, which is long to hear and changes with each update of the real time.
 */
@Composable
internal fun DepartureAnnouncement(line: LineDepartures?, now: Instant, modifier: Modifier = Modifier) {
    val text = line?.departures?.firstOrNull { !it.isCancelled }
        ?.let { countdown(it.time, now, madridTimeZone) }
        ?.takeIf { it.isMilestone }
        ?.let { countdown ->
            listOfNotNull(
                line.route?.spokenName,
                line.destination ?: stringResource(R.string.kit_departure_unknown_destination),
                spokenCountdown(countdown),
            ).joinToString()
        }
    // TalkBack says what changes in it, so it is always there. Without a size, it would not be for TalkBack.
    Spacer(
        modifier = modifier
            .size(1.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                if (text != null) contentDescription = text
            },
    )
}
