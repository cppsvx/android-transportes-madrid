package com.vxmad.transport.feature.cercanias

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.transit.kit.lines.LinesScreen

/** The lines of Cercanías, its stations under each line, and the way to their search. */
@Composable
fun CercaniasScreen(
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    onOpenStop: (StopRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinesScreen(CercaniasFeature.mode, onBack, onSearch, onOpenLine, modifier, onOpenStop)
}
