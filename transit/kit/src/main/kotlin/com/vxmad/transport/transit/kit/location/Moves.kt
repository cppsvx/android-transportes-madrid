package com.vxmad.transport.transit.kit.location

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/** The error of the location moves the user more than this all the time, and the lists must not dance. */
private const val MIN_MOVE_METRES = 20

/** Only the places that are far enough from the previous one. Null is that there is no place. */
internal fun <T : GeoPoint?> Flow<T>.withoutSmallMoves(): Flow<T> = distinctUntilChanged { old, new ->
    old == new || (old != null && new != null && old.metresTo(new) < MIN_MOVE_METRES)
}
