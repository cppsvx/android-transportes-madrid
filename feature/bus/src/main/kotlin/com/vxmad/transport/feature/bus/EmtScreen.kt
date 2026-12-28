package com.vxmad.transport.feature.bus

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.transit.kit.lines.LinesScreen

/** The lines of the EMT buses, and the way to the search of their stops. */
@Composable
fun EmtScreen(
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinesScreen(TransportMode.EMT_BUS, onBack, onSearch, onOpenLine, modifier)
}
