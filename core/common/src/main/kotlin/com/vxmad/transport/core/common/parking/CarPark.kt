package com.vxmad.transport.core.common.parking

import com.vxmad.transport.core.common.GeoPoint
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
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
    /** Null if they are not clear. */
    val hours: OpeningHours?,
)

/** What the service says of only one car park at a time. */
data class CarParkDetails(val rates: List<ParkingRate>, val hours: OpeningHours?)

/** When a car park is open. It closes after the minute [closes]. */
data class OpeningHours(val days: Set<DayOfWeek>, val opens: LocalTime, val closes: LocalTime) {
    val isAllDay get() = opens == startOfDay && closes >= lastMinute

    private companion object {
        val startOfDay = LocalTime(0, 0)
        val lastMinute = LocalTime(23, 59)
    }
}

/** How many cars fit in a car park at a moment. */
data class FreeSpaces(val count: Int, val at: Instant)

/**
 * A car park now. [freeSpaces] is null if nobody knows them, which is not the same as none. Its rates are those
 * of the day [ratesFrom].
 */
data class CarParkNow(val carPark: CarPark, val freeSpaces: FreeSpaces?, val ratesFrom: LocalDate) {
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
    /** The day of the car parks and the rates, unless a car park has newer ones. */
    val ratesFrom: LocalDate,
    val freeSpaces: FreeSpacesState,
)
