package com.vxmad.transport.transit.kit.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.CercaniasArea
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.alerts.MatchedAlert
import com.vxmad.transport.core.common.alerts.ModeAlerts
import com.vxmad.transport.core.common.area
import com.vxmad.transport.core.data.AlertRepository
import com.vxmad.transport.core.data.RouteRepository
import com.vxmad.transport.core.data.refresh.FeedRefresher
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.data.settings.SettingsRepository
import com.vxmad.transport.transit.kit.downloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * [modes] are those whose operator publishes alerts, and [downloads] is the state of those of the timetables.
 * [areasOfStops] has the areas of each station of Cercanías, by its id: some are of two. [city] is the chosen one,
 * or null for all.
 */
internal data class AlertsUiState(
    val modes: List<ModeAlerts>,
    val isRefreshing: Boolean = false,
    val downloads: Map<TransportMode, RefreshState> = emptyMap(),
    val areasOfStops: Map<String, Set<CercaniasArea>> = emptyMap(),
    val city: CercaniasArea? = null,
) {
    /** Those that have alerts, and the chosen one even if its alerts ended, so that its filter is visible. */
    val cities: List<CercaniasArea>
        get() = (modes.flatMap { it.alerts }.flatMap(::areasOf) + city).filterNotNull().distinct().sorted()

    /** Null if the alert is of the whole country, or of several areas. */
    fun areaOf(match: MatchedAlert): CercaniasArea? = areasOf(match).singleOrNull()

    /** Also if the alert is of the chosen city and of others, or it is not known of which ones. */
    fun isShown(match: MatchedAlert): Boolean {
        val areas = areasOf(match)
        return city == null || match.isAboutEverything || areas.isEmpty() || null in areas || city in areas
    }

    /** It has a null if the area of a line or of a station is not known. */
    private fun areasOf(match: MatchedAlert): Set<CercaniasArea?> =
        (match.routes.map { it.ref.area } + match.stops.flatMap { areasOfStops[it.id] ?: setOf(null) }).toSet()
}

class AlertsViewModel(
    private val alerts: AlertRepository,
    private val refresher: FeedRefresher,
    private val settings: SettingsRepository,
    routes: RouteRepository,
) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)
    private val areasOfStops =
        routes.stopsOfRoutes(TransportMode.CERCANIAS).map(::areasOfStops).flowOn(Dispatchers.Default)

    private val city = settings.settings.map { it.alertsCity }.distinctUntilChanged()

    /** Null while they are read. */
    internal val state: StateFlow<AlertsUiState?> =
        combine(alerts.alerts, isRefreshing, refresher.downloads(), areasOfStops, city, ::AlertsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun refresh() {
        // A second request would only wait for the first one.
        if (!isRefreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                alerts.refresh()
            } finally {
                isRefreshing.value = false
            }
        }
    }

    /** It is remembered also after the app restarts. Null is all the cities. */
    fun chooseCity(city: CercaniasArea?) {
        viewModelScope.launch { settings.update { it.copy(alertsCity = city) } }
    }

    /** The alerts need the timetable. The user asks for it, so it does not wait for Wi-Fi. */
    fun downloadTimetable(mode: TransportMode) = refresher.refreshNow(mode)
}

/** [stopsOfRoutes] has the ids of the stops by the id of the route. */
internal fun areasOfStops(stopsOfRoutes: Map<String, Set<String>>): Map<String, Set<CercaniasArea>> =
    buildMap<String, MutableSet<CercaniasArea>> {
        stopsOfRoutes.forEach { (routeId, stopIds) ->
            val area = RouteRef(TransportMode.CERCANIAS, routeId).area ?: return@forEach
            stopIds.forEach { getOrPut(it) { mutableSetOf() } += area }
        }
    }
