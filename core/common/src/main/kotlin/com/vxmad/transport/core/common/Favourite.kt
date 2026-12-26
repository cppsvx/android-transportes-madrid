package com.vxmad.transport.core.common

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

    companion object {
        fun of(stop: StopRef) = Favourite(FavouriteType.STOP, stop.mode.name, stop.id)
    }
}
