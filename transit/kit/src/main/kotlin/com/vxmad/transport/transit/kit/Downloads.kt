package com.vxmad.transport.transit.kit

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The state of the download of each mode. */
fun FeedRefresher.downloads(): Flow<Map<TransportMode, RefreshState>> =
    combine(TransportMode.entries.map { mode -> state(mode).map { mode to it } }) { it.toMap() }

/** The state of the downloads of all the modes together. */
fun FeedRefresher.download(): Flow<RefreshState> = downloads().map { it.values.together() }.distinctUntilChanged()

/** One that is running says more than one that waits for a connection. */
internal fun Collection<RefreshState>.together(): RefreshState = when {
    RefreshState.RUNNING in this -> RefreshState.RUNNING
    RefreshState.WAITING in this -> RefreshState.WAITING
    else -> RefreshState.IDLE
}

/** The user asks for it, so it does not wait for Wi-Fi. */
fun FeedRefresher.downloadAll() = TransportMode.entries.forEach(::refreshNow)
