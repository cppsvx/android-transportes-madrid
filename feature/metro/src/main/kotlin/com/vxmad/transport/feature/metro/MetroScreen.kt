package com.vxmad.transport.feature.metro

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.transit.kit.lines.LinesScreen

/** The lines of Metro, and the way to the search of its stations. */
@Composable
fun MetroScreen(
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinesScreen(MetroFeature.mode, onBack, onSearch, onOpenLine, modifier)
}
