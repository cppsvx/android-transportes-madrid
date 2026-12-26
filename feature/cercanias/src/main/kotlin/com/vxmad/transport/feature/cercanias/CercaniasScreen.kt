package com.vxmad.transport.feature.cercanias

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.transit.kit.lines.LinesScreen

/** The lines of Cercanías, and the way to the search of its stations. */
@Composable
fun CercaniasScreen(
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinesScreen(CercaniasFeature.mode, onBack, onSearch, onOpenLine, modifier)
}
