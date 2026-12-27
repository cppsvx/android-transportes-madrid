package com.vxmad.transport.feature.widgets

import com.vxmad.transport.core.common.TransportMode

// Android creates a receiver each time that it calls it, so its widget lives outside of it.
private val metroWidget = StopWidget(TransportMode.METRO)
private val cercaniasWidget = StopWidget(TransportMode.CERCANIAS)
private val emtBusWidget = StopWidget(TransportMode.EMT_BUS)
private val interurbanBusWidget = StopWidget(TransportMode.INTERURBAN_BUS)

internal class MetroWidgetReceiver : StopWidgetReceiver(metroWidget)

internal class CercaniasWidgetReceiver : StopWidgetReceiver(cercaniasWidget)

internal class EmtBusWidgetReceiver : StopWidgetReceiver(emtBusWidget)

internal class InterurbanBusWidgetReceiver : StopWidgetReceiver(interurbanBusWidget)

/** Each one is also in the manifest, with its name. */
internal val widgetTypes = listOf(
    WidgetType(MetroWidgetReceiver::class.java, metroWidget),
    WidgetType(CercaniasWidgetReceiver::class.java, cercaniasWidget),
    WidgetType(EmtBusWidgetReceiver::class.java, emtBusWidget),
    WidgetType(InterurbanBusWidgetReceiver::class.java, interurbanBusWidget),
)
