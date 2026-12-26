package com.vxmad.transport.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class NearbyStopsTest {
    /** Cercanías stations, where they are in the city. */
    private val stations = listOf(
        stop("Chamartín", 40.4718, -3.6823),
        stop("Nuevos Ministerios", 40.4452, -3.6926),
        stop("Recoletos", 40.4231, -3.6908),
        stop("Sol", 40.4169, -3.7034),
        stop("Embajadores", 40.4044, -3.7026),
        stop("Atocha", 40.4066, -3.6893),
    )

    @Test
    fun `the order is that of the city at three places`() {
        fun nearest(latitude: Double, longitude: Double) =
            stations.nearestTo(GeoPoint(latitude, longitude), limit = 3).map { it.stop.name }

        assertEquals(listOf("Sol", "Recoletos", "Embajadores"), nearest(40.4168, -3.7038))
        assertEquals(listOf("Atocha", "Embajadores", "Sol"), nearest(40.4065, -3.6883))
        assertEquals(listOf("Chamartín", "Nuevos Ministerios", "Recoletos"), nearest(40.4722, -3.6824))
    }

    @Test
    fun `a degree to the east is shorter than one to the north`() {
        val place = GeoPoint(40.4, -3.7)

        assertEquals(1_112.0, place.metresTo(GeoPoint(40.41, -3.7)), 1.0)
        assertEquals(847.0, place.metresTo(GeoPoint(40.4, -3.69)), 1.0)
        assertEquals(0.0, place.metresTo(place), 0.0)
    }

    @Test
    fun `there can be fewer stops than the limit`() {
        val place = GeoPoint(40.4, -3.7)

        assertEquals(stations.size, stations.nearestTo(place, limit = 50).size)
        assertEquals(emptyList<NearbyStop>(), emptyList<Stop>().nearestTo(place, limit = 5))
    }

    private fun stop(name: String, latitude: Double, longitude: Double) = Stop(
        mode = TransportMode.CERCANIAS,
        id = name,
        code = null,
        name = name,
        description = null,
        latitude = latitude,
        longitude = longitude,
        isWheelchairAccessible = null,
    )
}
