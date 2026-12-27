package com.vxmad.transport.feature.planner.journey

import com.vxmad.transport.core.common.StopRef

/** Where the screens of a journey go. */
class JourneyNavigation(
    val onBack: () -> Unit,
    /** The journey is not known any more. It has to return to the list, which looks for the journeys again. */
    val onMissing: () -> Unit,
    val onOpenStop: (StopRef) -> Unit,
)
