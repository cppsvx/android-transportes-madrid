package com.vxmad.transport.transit.kit

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Whether the timetable of any mode is being downloaded. */
internal fun FeedRefresher.isDownloading(): Flow<Boolean> =
    combine(TransportMode.entries.map(::state)) { states -> RefreshState.RUNNING in states }.distinctUntilChanged()

/** The user asks for it, so it does not wait for Wi-Fi. */
internal fun FeedRefresher.downloadAll() = TransportMode.entries.forEach(::refreshNow)
