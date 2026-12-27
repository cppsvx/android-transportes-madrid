package com.vxmad.transport.core.common.bikes

import com.vxmad.transport.core.common.GeoPoint
import kotlin.time.Instant

/** A bike sharing operator. Their names are saved with the favourites, so do not change them. */
enum class BikeSystem {
    BICIMAD,
}

data class BikeStationRef(val system: BikeSystem, val id: String)

/** A place to take and leave the bikes of any operator. */
data class GenericBikeStation(
    val ref: BikeStationRef,
    val name: String,
    val address: String?,
    val place: GeoPoint,
    /** Null if the operator says nothing about this station. */
    val availability: BikeAvailability?,
)

/** What there is in a station now. */
data class BikeAvailability(
    /** Those that work and can be taken. */
    val bikes: Int,
    /** The free ones. Null if the station has no docks. */
    val docks: Int?,
    /** False if the station does not lend bikes now, whatever [bikes] says. */
    val canTake: Boolean,
    /** False if the station does not take bikes back now, whatever [docks] says. */
    val canLeave: Boolean,
) {
    val isInService get() = canTake || canLeave
}

enum class BikesState {
    LOADING,
    LOADED,

    /** Nobody knows now how many bikes there are. */
    UNAVAILABLE,
}

/** The stations of an operator. There are none, and no [updatedAt], if they are not [BikesState.LOADED]. */
data class SystemBikes(
    val system: BikeSystem,
    val state: BikesState,
    val stations: List<GenericBikeStation> = emptyList(),
    /** When the operator wrote the data. */
    val updatedAt: Instant? = null,
)
