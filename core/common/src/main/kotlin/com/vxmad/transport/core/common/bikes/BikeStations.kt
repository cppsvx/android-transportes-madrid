package com.vxmad.transport.core.common.bikes

import com.vxmad.transport.core.common.GeoPoint
import kotlin.time.Instant

/** A bike sharing operator. Their names are saved with the favourites, so do not change them. */
enum class BikeSystem {
    BICIMAD,

    /** That of Boadilla del Monte. Many of its stations are areas without docks. */
    BIBO,

    /** That of Rivas-Vaciamadrid. Its data has no licence: see F17c in docs/DATA_SOURCES.md. */
    RIVAS,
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

/** How easy it is to take a bike from a station. */
enum class BikeLevel {
    MANY,

    /** They can be gone before the user arrives. */
    FEW,
    NONE,

    /** The station is out of service, or its operator says nothing about it. */
    UNKNOWN,
}

const val MAX_FEW_BIKES = 3

val GenericBikeStation.level: BikeLevel
    get() = when {
        availability?.isInService != true -> BikeLevel.UNKNOWN
        !availability.canTake || availability.bikes == 0 -> BikeLevel.NONE
        availability.bikes <= MAX_FEW_BIKES -> BikeLevel.FEW
        else -> BikeLevel.MANY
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
