package com.vxmad.transport.transit.kit.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.R

private val spaces = Regex("\\s+")

@Composable
internal fun StopRow(stop: Stop) {
    ListCell(title = stop.name, subtitle = stopDetails(stop), leading = { ModeBadge(stop.mode) })
}

/** What tells apart the stops with the same name, such as the two sides of a street. */
@Composable
private fun stopDetails(stop: Stop): String? = listOfNotNull(
    stop.code?.let { stringResource(R.string.kit_stop_code, it) },
    // CRTM writes addresses with several spaces together.
    stop.description?.replace(spaces, " "),
).joinToString(" · ").ifEmpty { null }

/** For previews and tests. */
internal fun previewStop(mode: TransportMode, name: String, code: String? = null, description: String? = null) = Stop(
    mode = mode,
    id = code ?: name,
    code = code,
    name = name,
    description = description,
    latitude = 40.4,
    longitude = -3.7,
    isWheelchairAccessible = null,
)
