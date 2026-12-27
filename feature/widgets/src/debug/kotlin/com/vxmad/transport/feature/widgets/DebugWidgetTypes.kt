package com.vxmad.transport.feature.widgets

import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode

private val debugWidget =
    StopWidget(TransportMode.CERCANIAS, fixedStop = StopRef(TransportMode.CERCANIAS, "18000"))

/** The trains of Madrid-Atocha, to try the foundation of the widgets. */
internal class DebugWidgetReceiver : StopWidgetReceiver(debugWidget)

internal val debugWidgetTypes = listOf(WidgetType(DebugWidgetReceiver::class.java, debugWidget))
