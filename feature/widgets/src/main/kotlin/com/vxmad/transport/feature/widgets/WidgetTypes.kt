package com.vxmad.transport.feature.widgets

import com.vxmad.transport.core.common.TransportMode

// Android creates a receiver each time that it calls it, so its widget lives outside of it.
private val metroWidget = StopWidget(TransportMode.METRO)
private val emtBusWidget = StopWidget(TransportMode.EMT_BUS)

internal class MetroWidgetReceiver : StopWidgetReceiver(metroWidget)

internal class EmtBusWidgetReceiver : StopWidgetReceiver(emtBusWidget)

/** Each one is also in the manifest, with its name. */
internal val widgetTypes = listOf(
    WidgetType(MetroWidgetReceiver::class.java, metroWidget),
    WidgetType(EmtBusWidgetReceiver::class.java, emtBusWidget),
) + debugWidgetTypes
