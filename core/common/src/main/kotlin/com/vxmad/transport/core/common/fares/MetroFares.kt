package com.vxmad.transport.core.common.fares

/** A part of Metro with its own [tickets], which are valid for the trips that do not leave it. */
data class MetroNetworkFares(val stationIds: Set<String>, val tickets: List<FareProduct>)

/** What a trip needs: one of the [tickets] and, if it is not null, also the [supplement]. */
data class TripFares(val tickets: List<FareProduct>, val supplement: FareProduct?)

/** Which ticket each trip of Metro needs. */
data class MetroFares(
    /** They are out of the zone A, but for the stations [alsoInZoneA]. */
    private val networks: List<MetroNetworkFares>,
    private val alsoInZoneA: Set<String>,
    /** Those of the zone A, where every other station is. */
    private val zoneA: List<FareProduct>,
    /** They are valid everywhere, and cost more. */
    private val combined: List<FareProduct>,
    private val airportStations: Set<String>,
    private val airportSupplement: FareProduct,
) {
    /** The tickets for a trip between two stations, with the single one first. Null if both are the same station. */
    fun faresOf(originId: String, destinationId: String): TripFares? {
        if (originId == destinationId) return null
        val ends = setOf(originId, destinationId)
        val network = networks.find { it.stationIds.containsAll(ends) }
        val tickets = network?.tickets ?: if (ends.all(::isInZoneA)) zoneA else combined
        return TripFares(tickets, airportSupplement.takeIf { ends.any(airportStations::contains) })
    }

    private fun isInZoneA(stationId: String) =
        stationId in alsoInZoneA || networks.none { stationId in it.stationIds }
}
