package com.vxmad.transport.core.common.parking

import com.vxmad.transport.core.common.GeoPoint
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** A public car park of the city. */
data class CarPark(
    val id: String,
    val name: String,
    val address: String?,
    val place: GeoPoint,
    /** Of the city, such as "Salamanca". */
    val district: String,
    /** Empty if nobody says them. */
    val rates: List<ParkingRate>,
)

/** How many cars fit in a car park at a moment. */
data class FreeSpaces(val count: Int, val at: Instant)

/** A car park now. [freeSpaces] is null if nobody knows them, which is not the same as none. */
data class CarParkNow(val carPark: CarPark, val freeSpaces: FreeSpaces?) {
    val level get() = parkingLevel(freeSpaces?.count)
}

/** How easy it is to park. */
enum class ParkingLevel {
    MANY,

    /** They can be gone before the user arrives. */
    FEW,
    NONE,

    /** Most of the car parks do not say it. */
    UNKNOWN,
}

const val MAX_FEW_SPACES = 10

fun parkingLevel(freeSpaces: Int?): ParkingLevel = when {
    freeSpaces == null -> ParkingLevel.UNKNOWN
    freeSpaces == 0 -> ParkingLevel.NONE
    freeSpaces <= MAX_FEW_SPACES -> ParkingLevel.FEW
    else -> ParkingLevel.MANY
}

enum class FreeSpacesState {
    LOADING,
    LOADED,

    /** Nobody knows now the free spaces of any car park. */
    UNAVAILABLE,
}

/** All the car parks. They and their rates are always there; the free spaces need a connection. */
data class Parking(
    val carParks: List<CarParkNow>,
    /** The day of the car parks and the rates. */
    val ratesFrom: LocalDate,
    val freeSpaces: FreeSpacesState,
)
