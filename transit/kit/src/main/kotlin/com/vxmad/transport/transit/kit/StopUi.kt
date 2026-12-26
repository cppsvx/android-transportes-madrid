package com.vxmad.transport.transit.kit

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode

private val spaces = Regex("\\s+")

/** What tells apart the stops with the same name, such as the two sides of a street. */
@Composable
internal fun stopDetails(stop: Stop): String? = listOfNotNull(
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
