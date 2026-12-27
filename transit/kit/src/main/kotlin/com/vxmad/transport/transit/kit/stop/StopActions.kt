package com.vxmad.transport.transit.kit.stop

import com.vxmad.transport.core.common.RouteRef

/** What the user can do in the screen of a stop. */
internal class StopActions(
    val onBack: () -> Unit,
    val onOpenRoute: (RouteRef) -> Unit,
    val onToggleFavourite: () -> Unit,
    val onRefresh: () -> Unit,
    val onUpdateTimetable: () -> Unit,
    /** Null for all the directions. */
    val onSelectDirection: (Int?) -> Unit,
    /** Null hides the button. */
    val onOpenFares: (() -> Unit)? = null,
)
