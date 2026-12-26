package com.vxmad.transport.feature.bus

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.transit.kit.lines.LinesScreen

/** The lines of the interurban buses, and the way to the search of their stops. */
@Composable
fun InterurbanScreen(
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenLine: (RouteRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinesScreen(InterurbanFeature.mode, onBack, onSearch, onOpenLine, modifier)
}
