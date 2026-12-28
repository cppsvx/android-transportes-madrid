package com.vxmad.transport.core.common.alerts

import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.areaCode
import kotlin.time.Instant

/** An alert that is active, with the lines and the stops of the timetable that it is about. */
data class MatchedAlert(
    val alert: ServiceAlert,
    /** All the routes of each line, because an operator can publish a line as several. */
    val routes: List<Route>,
    val stops: List<Stop>,
    /** Like those of [alert], but only with what is in the timetable, and with every route of each line. */
    private val targets: List<MatchedTarget>,
) {
    val isAboutEverything: Boolean = targets.any { it.routeIds == null && it.stopId == null }

    /** The alert is about the line, at some of its stops at least. */
    fun isAbout(route: RouteRef): Boolean =
        route.mode == alert.mode && targets.any { it.isAbout(route) && (it.routeIds != null || it.stopId == null) }

    /** The alert is about the stop itself, or about a line there. An alert of a whole line is not. */
    fun isAbout(stop: StopRef): Boolean = stop.mode == alert.mode && targets.any { it.stopId == stop.id }

    /** The alert is about what the line does at the stop. Those of the stop itself, such as a lift, are not. */
    fun isAbout(route: RouteRef, stop: StopRef): Boolean = isAbout(route) &&
        targets.any { it.isAbout(route) && (it.stopId == null || (it.stopId == stop.id && it.routeIds != null)) }

    /**
     * The alert matters to who rides [route] by [stopIds], in order. An alert of a stop itself matters
     * only where they get on and off.
     */
    fun isAboutRide(route: RouteRef, stopIds: List<String>): Boolean = route.mode == alert.mode && targets.any {
        when {
            it.stopId == null -> it.isAbout(route)
            it.routeIds == null -> it.stopId == stopIds.first() || it.stopId == stopIds.last()
            else -> it.isAbout(route) && it.stopId in stopIds
        }
    }
}

/** Null [routeIds] are all the lines, and a null [stopId] is every stop. */
data class MatchedTarget(val routeIds: Set<String>?, val stopId: String?) {
    internal fun isAbout(route: RouteRef) = routeIds == null || route.id in routeIds
}

/**
 * The alerts that are active at [now] and are about something in [routes] or [stops], which are those
 * of one mode. The others are left out: the alerts can be newer than the timetable.
 *
 * First those of the lines and then those of the stops, and the last ones to start go before.
 */
fun List<ServiceAlert>.matchedWith(routes: List<Route>, stops: List<Stop>, now: Instant): List<MatchedAlert> {
    val timetable = AlertTimetable(routes, stops)
    return filter { it.isActiveAt(now) }
        .mapNotNull(timetable::match)
        .sortedWith(
            compareBy<MatchedAlert> { it.routes.isEmpty() && !it.isAboutEverything }
                .thenByDescending { it.alert.startedAt(now) },
        )
}

/** When it began, or null if the operator does not say it. At [now] it is active. */
fun ServiceAlert.startedAt(now: Instant): Instant? = periods.filter { now in it }.mapNotNull { it.start }.minOrNull()

private class AlertTimetable(private val routes: List<Route>, private val stops: List<Stop>) {
    private val routesById = routes.associateBy { it.id }
    private val routesByLine = routes.groupBy { it.ref.areaCode to it.shortName }
    private val stopIds = stops.mapTo(HashSet()) { it.id }

    /** Null if the alert is about nothing that is here. */
    fun match(alert: ServiceAlert): MatchedAlert? {
        val targets = alert.targets.mapNotNull(::match).distinct()
        if (targets.isEmpty()) return null
        val routeIds = targets.flatMapTo(HashSet()) { it.routeIds.orEmpty() }
        val targetStops = targets.mapNotNullTo(HashSet()) { it.stopId }
        return MatchedAlert(
            alert = alert,
            routes = routes.filter { it.id in routeIds },
            stops = stops.filter { it.id in targetStops },
            targets = targets,
        )
    }

    private fun match(target: AlertTarget): MatchedTarget? {
        val route = routesById[target.routeId]
        val isHere = (target.routeId == null || route != null) && (target.stopId == null || target.stopId in stopIds)
        return if (isHere) MatchedTarget(route?.let(::sameLine), target.stopId) else null
    }

    private fun sameLine(route: Route): Set<String> = if (route.shortName == null) {
        setOf(route.id)
    } else {
        routesByLine.getValue(route.ref.areaCode to route.shortName).map { it.id }.toSet()
    }
}
