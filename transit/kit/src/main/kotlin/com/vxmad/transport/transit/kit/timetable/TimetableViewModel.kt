package com.vxmad.transport.transit.kit.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.lines.DayType
import com.vxmad.transport.core.data.LineRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.feeds.madridTimeZone
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.todayIn
import kotlin.time.Clock

private const val STOP_TIMEOUT_MILLIS = 5_000L

class TimetableViewModel(
    private val ref: TimetableRef,
    lines: LineRepository,
    private val refresher: FeedRefresher,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<TimetableUiState> =
        combine(lines.line(ref.route) { it.timetableOf(ref) }, refresher.state(ref.route.mode)) { timetable, refresh ->
            timetableState(timetable, refresh, today = DayType.of(clock.todayIn(madridTimeZone)))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TimetableUiState.Loading)

    /** The user asks for it, so it does not wait for Wi-Fi. */
    fun updateTimetable() = refresher.refreshNow(ref.route.mode)
}
