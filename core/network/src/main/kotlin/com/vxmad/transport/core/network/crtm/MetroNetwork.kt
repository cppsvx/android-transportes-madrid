package com.vxmad.transport.core.network.crtm

import com.vxmad.transport.core.common.GeoPoint

/** The lines and stations of Metro de Madrid and of its light metro. CRTM publishes them without any time. */
data class MetroNetwork(
    val stations: List<MetroStation>,
    val itineraries: List<MetroItinerary>,
    /** Changes when the content does. */
    val version: String,
)

/** The part of a station that belongs to one line. */
data class MetroStation(
    val id: String,
    /** The same one for the lines that share a station, or that are joined by a corridor. */
    val complexId: String,
    val name: String,
    val address: String?,
    val location: GeoPoint,
    /** Null if only a part of the station is accessible. */
    val isWheelchairAccessible: Boolean?,
    val isLightMetro: Boolean = false,
)

/** The way of the trains of a line in one direction. */
data class MetroItinerary(
    val id: Int,
    /** What people call the line. Two itineraries have the same one if passengers change trains in the middle. */
    val line: String,
    /** 0 or 1. */
    val direction: Int,
    /** In order. A circular line has the first one again at the end. */
    val stationIds: List<String>,
    /** From the first station to the last one. Null if some part is missing. */
    val path: List<GeoPoint>?,
)
