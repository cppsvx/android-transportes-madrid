package com.vxmad.transport.feature.bikes

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.metresTo

/** [distanceMetres] is in a straight line. It is null if nobody knows where the user is. */
internal data class NearbyBikes(val station: GenericBikeStation, val distanceMetres: Double?)

internal fun GenericBikeStation.from(place: GeoPoint?) = NearbyBikes(this, place?.metresTo(this.place))

/** From near to far, or in the same order without a [place]. */
internal fun List<GenericBikeStation>.nearestTo(place: GeoPoint?): List<NearbyBikes> {
    val stations = map { it.from(place) }
    return if (place == null) stations else stations.sortedBy { it.distanceMetres }
}
