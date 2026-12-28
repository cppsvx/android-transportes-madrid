package com.vxmad.transport.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.vxmad.transport.R
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.feature.city.fares.FareTripEnd
import com.vxmad.transport.feature.city.fares.FaresStart
import com.vxmad.transport.feature.planner.JourneyEnd
import com.vxmad.transport.flags.FeatureFlag
import com.vxmad.transport.transit.kit.timetable.TimetableRef
import kotlinx.serialization.Serializable
import com.vxmad.transport.feature.city.R as CityR

/** The Home tab: [HomeRoute], where it starts, and the screens that open from it. */
@Serializable
data object HomeGraph

@Serializable
data object HomeRoute

/** The search of the stops of a mode or, without it, of all of them. [mode] is as in [StopRoute]. */
@Serializable
data class SearchRoute(val mode: String? = null) {
    constructor(mode: TransportMode) : this(mode.name)

    fun toMode() = mode?.let(TransportMode::valueOf)
}

/** The lines of Metro. */
@Serializable
data object MetroRoute

/** The lines of Cercanías. */
@Serializable
data object CercaniasRoute

/** The lines of the EMT buses. */
@Serializable
data object EmtRoute

/** The lines of the interurban buses. */
@Serializable
data object InterurbanRoute

/** The route of the lines of a [mode]. */
internal fun linesRouteOf(mode: TransportMode): Any = when (mode) {
    TransportMode.METRO -> MetroRoute
    TransportMode.CERCANIAS -> CercaniasRoute
    TransportMode.EMT_BUS -> EmtRoute
    TransportMode.INTERURBAN_BUS -> InterurbanRoute
}

/** The service alerts of every mode. */
@Serializable
data object AlertsRoute

/** The public car parks. */
@Serializable
data object ParkingRoute

/** The stations of the shared bikes, with one of them open if there is a [stationId]. [system] is its [BikeSystem]. */
@Serializable
data class BikesRoute(val system: String? = null, val stationId: String? = null) {
    constructor(station: BikeStationRef) : this(station.system.name, station.id)

    fun toStation() = if (system != null && stationId != null) {
        BikeStationRef(BikeSystem.valueOf(system), stationId)
    } else {
        null
    }
}

/** The stops near the user. */
@Serializable
data object NearbyRoute

/** The map to choose the place of a [NearPlaceRoute]. */
@Serializable
data object PlaceOnMapRoute

/** The stops near a place of the map. The location of the user never goes in a route: Android saves them. */
@Serializable
data class NearPlaceRoute(val latitude: Double, val longitude: Double) {
    constructor(place: GeoPoint) : this(place.latitude, place.longitude)

    fun toPoint() = GeoPoint(latitude, longitude)
}

/** [mode] is the name of a [TransportMode], so that the route has only plain texts. */
@Serializable
data class StopRoute(val mode: String, val stopId: String) {
    constructor(stop: StopRef) : this(stop.mode.name, stop.id)

    /** Null if the mode does not exist, because a deep link can come from another app. */
    fun toRefOrNull() = TransportMode.entries.find { it.name == mode }?.let { StopRef(it, stopId) }
}

/** The fares of a mode. [originId] is a station of Metro where a trip starts, or null. [mode] is as in [StopRoute]. */
@Serializable
data class FaresRoute(val mode: String, val originId: String? = null) {
    constructor(mode: TransportMode) : this(mode.name)

    constructor(stop: StopRef) : this(stop.mode.name, stop.id.takeIf { stop.mode == TransportMode.METRO })

    fun toStart() = FaresStart(TransportMode.valueOf(mode), originId)
}

/** The search of a station for a trip of [FaresRoute]. [end] is the name of a [FareTripEnd]. */
@Serializable
data class ChooseFareStationRoute(val end: String) {
    constructor(end: FareTripEnd) : this(end.name)

    fun toEnd() = FareTripEnd.valueOf(end)
}

/** The map over a stop. [mode] is as in [StopRoute]. */
@Serializable
data class StopOnMapRoute(val mode: String, val stopId: String) {
    constructor(stop: StopRef) : this(stop.mode.name, stop.id)

    fun toRef() = StopRef(TransportMode.valueOf(mode), stopId)
}

/** The screen of a line, which GTFS calls route. [mode] is as in [StopRoute]. */
@Serializable
data class LineRoute(val mode: String, val routeId: String) {
    constructor(route: RouteRef) : this(route.mode.name, route.id)

    fun toRef() = RouteRef(TransportMode.valueOf(mode), routeId)
}

/** The map of a line, in one direction. [mode] is as in [StopRoute]. */
@Serializable
data class LineOnMapRoute(val mode: String, val routeId: String, val directionId: Int) {
    constructor(route: RouteRef, directionId: Int) : this(route.mode.name, route.id, directionId)

    fun toRef() = RouteRef(TransportMode.valueOf(mode), routeId)
}

/** The timetable of a line at a stop. [mode] is as in [StopRoute]. */
@Serializable
data class TimetableRoute(val mode: String, val routeId: String, val directionId: Int, val stopId: String) {
    constructor(timetable: TimetableRef) : this(
        mode = timetable.route.mode.name,
        routeId = timetable.route.id,
        directionId = timetable.directionId,
        stopId = timetable.stopId,
    )

    fun toRef() = TimetableRef(RouteRef(TransportMode.valueOf(mode), routeId), directionId, stopId)
}

/** The Map tab: [MapRoute], where it starts, and the screens that open from it. */
@Serializable
data object MapGraph

@Serializable
data object MapRoute

/** The Planner tab: [PlannerRoute], where it starts, and the screens that open from it. */
@Serializable
data object PlannerGraph

@Serializable
data object PlannerRoute

/** The ways to choose where a journey starts or ends. [end] is the name of a [JourneyEnd]. */
@Serializable
data class ChoosePlaceRoute(val end: String) {
    constructor(end: JourneyEnd) : this(end.name)

    fun toEnd() = JourneyEnd.valueOf(end)
}

/** The search of a stop for a journey. [end] is as in [ChoosePlaceRoute]. */
@Serializable
data class ChooseStopRoute(val end: String) {
    constructor(end: JourneyEnd) : this(end.name)

    fun toEnd() = JourneyEnd.valueOf(end)
}

/** The map to choose a place for a journey. [end] is as in [ChoosePlaceRoute]. */
@Serializable
data class ChooseOnMapRoute(val end: String) {
    constructor(end: JourneyEnd) : this(end.name)

    fun toEnd() = JourneyEnd.valueOf(end)
}

/** The journeys. What the user asked for is not here, because it can have their location. */
@Serializable
data object JourneysRoute

/** The journey in the position [index] of [JourneysRoute]. */
@Serializable
data class JourneyRoute(val index: Int)

/** The map of a ride. [journey] is as in [JourneyRoute], and [leg] is the position in it. */
@Serializable
data class RideOnMapRoute(val journey: Int, val leg: Int)

/** The Favourites tab: [FavouritesRoute], where it starts, and the screens that open from it. */
@Serializable
data object FavouritesGraph

@Serializable
data object FavouritesRoute

/** The Weather tab. It has no graph, because no screen opens from it. */
@Serializable
data object WeatherRoute

/** The tabs of the bottom bar, in display order. They are one more than the five that Material recommends at most. */
enum class TopLevelDestination(
    /** The graph of the tab, or its only screen. */
    val route: Any,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
    /** Without this flag the tab is hidden. Null if it is always there. */
    val flag: FeatureFlag? = null,
) {
    HOME(HomeGraph, R.string.tab_home, R.drawable.ic_home),
    MAP(MapGraph, R.string.tab_map, R.drawable.ic_map),
    PLANNER(PlannerGraph, R.string.tab_planner, R.drawable.ic_planner),
    FAVOURITES(FavouritesGraph, R.string.tab_favourites, R.drawable.ic_favourites, FeatureFlag.FAVOURITES_TAB),
    WEATHER(WeatherRoute, R.string.tab_weather, CityR.drawable.city_ic_sun_cloud, FeatureFlag.WEATHER_TAB),
    SETTINGS(SettingsGraph, R.string.settings_title, R.drawable.ic_settings),
}
