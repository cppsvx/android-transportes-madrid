package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.search.StopSearchIndex
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Searches the stops of every mode that are saved on the phone. */
class StopSearchRepository(modes: TransportModeRepository, stops: StopRepository, dispatcher: CoroutineDispatcher) {
    /**
     * An index of every stop. There is a new one after each update of a timetable. It is created
     * when somebody collects this, so share it instead of collecting it for each search.
     */
    val index: Flow<StopSearchIndex> =
        combine(modes.modes.map { mode -> stops.stops(mode).map { it.value }.distinctUntilChanged() }) { it }
            .conflate()
            .map { lists -> StopSearchIndex(lists.flatMap { it }) }
            .flowOn(dispatcher)
}
