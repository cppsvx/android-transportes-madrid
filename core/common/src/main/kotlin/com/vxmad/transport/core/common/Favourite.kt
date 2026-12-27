package com.vxmad.transport.core.common

import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem

enum class FavouriteType { STOP, ROUTE, BIKE_STATION }

/** Something that the user starred. It is only a reference: its data can change or disappear with a new timetable. */
data class Favourite(
    val type: FavouriteType,
    /** Who gave the [id]: the name of a [TransportMode], or the system of a bike station. */
    val source: String,
    val id: String,
) {
    /** Null if it is not a stop, or its mode is not known. */
    fun toStopRef(): StopRef? {
        if (type != FavouriteType.STOP) return null
        return TransportMode.entries.find { it.name == source }?.let { StopRef(it, id) }
    }

    /** Null if it is not a bike station, or its system is not known. */
    fun toBikeStationRef(): BikeStationRef? {
        if (type != FavouriteType.BIKE_STATION) return null
        return BikeSystem.entries.find { it.name == source }?.let { BikeStationRef(it, id) }
    }

    companion object {
        fun of(stop: StopRef) = Favourite(FavouriteType.STOP, stop.mode.name, stop.id)

        fun of(station: BikeStationRef) = Favourite(FavouriteType.BIKE_STATION, station.system.name, station.id)
    }
}
