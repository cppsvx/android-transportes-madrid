package com.vxmad.transport.transit.kit.stop

/** What the user can do in the screen of a stop. */
internal class StopActions(
    val onBack: () -> Unit,
    val onToggleFavourite: () -> Unit,
    val onRefresh: () -> Unit,
    val onUpdateTimetable: () -> Unit,
    /** Null for all the directions. */
    val onSelectDirection: (Int?) -> Unit,
)
