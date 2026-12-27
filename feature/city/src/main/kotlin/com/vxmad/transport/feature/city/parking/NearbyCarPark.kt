package com.vxmad.transport.feature.city.parking

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.metresTo
import com.vxmad.transport.core.common.parking.CarParkNow
import java.text.Collator
import java.util.Locale

/** [distanceMetres] is in a straight line. It is null if nobody knows where the user is. */
internal data class NearbyCarPark(val now: CarParkNow, val distanceMetres: Double?)

internal fun CarParkNow.from(place: GeoPoint?) = NearbyCarPark(this, place?.metresTo(carPark.place))

/**
 * The car parks of each district, in alphabetical order. From a [place], the nearest districts go first, and
 * the nearest car parks of each one.
 */
internal fun List<CarParkNow>.byDistrict(place: GeoPoint?): Map<String, List<NearbyCarPark>> {
    val names = Collator.getInstance(Locale.forLanguageTag("es"))
    val carParks = map { it.from(place) }
    val inOrder = if (place == null) {
        carParks.sortedWith(
            compareBy<NearbyCarPark, String>(names::compare) { it.now.carPark.district }
                .thenBy(names::compare) { it.now.carPark.name },
        )
    } else {
        carParks.sortedBy { it.distanceMetres }
    }
    return inOrder.groupBy { it.now.carPark.district }
}
