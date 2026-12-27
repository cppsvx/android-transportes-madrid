// The coordinates, the minutes and the free spaces of real car parks.
@file:Suppress("MagicNumber")

package com.vxmad.transport.feature.city.parking

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.parking.CarPark
import com.vxmad.transport.core.common.parking.CarParkNow
import com.vxmad.transport.core.common.parking.FreeSpaces
import com.vxmad.transport.core.common.parking.FreeSpacesState
import com.vxmad.transport.core.common.parking.OpeningHours
import com.vxmad.transport.core.common.parking.Parking
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.time.Instant

private val copyDay = LocalDate(2026, 12, 27)

/** From Monday to Friday, like the one of Plaza Mayor. */
private val hours = OpeningHours(DayOfWeek.entries.take(5).toSet(), LocalTime(0, 0), LocalTime(23, 59))

/** For previews and tests. */
internal fun previewParking() = Parking(
    carParks = listOf(
        carPark("15", "Jacinto Benavente", "Centro", GeoPoint(40.414267, -3.703448), rates(), free = 0),
        carPark("84", "Plaza Mayor", "Centro", GeoPoint(40.415868, -3.706896), dearRates(), free = 33),
        carPark("99", "Olavide", "Chamberí", GeoPoint(40.432700, -3.701100), listOf(maximum(0, "32")), free = 1),
        carPark("4", "Encuentro", "Moratalaz", GeoPoint(40.405464, -3.651354), emptyList()),
        carPark("75", "Amparo", "Centro", GeoPoint(40.407933, -3.701445), contradictoryRates()),
    ),
    ratesFrom = copyDay,
    freeSpaces = FreeSpacesState.LOADED,
)

private fun rates() =
    listOf(perMinute(0, 30, "0.0409"), perMinute(31, 90, "0.0366"), perMinute(91, 660, "0.0489"), maximum(661, "31.25"))

private fun dearRates() =
    listOf(perMinute(0, 30, "0.0425"), perMinute(31, 90, "0.0381"), perMinute(91, 660, "0.0508"), maximum(661, "32.50"))

private fun contradictoryRates() = listOf(perMinute(0, 60, "0.0530"), perMinute(0, 1440, "0.0320"))

private fun perMinute(from: Int, to: Int, price: String) =
    ParkingRate(from, to, checkNotNull(Money.parse(price)), RateUnit.PER_MINUTE)

private fun maximum(from: Int, price: String) =
    ParkingRate(from, toMinute = 1440, checkNotNull(Money.parse(price)), RateUnit.TOTAL)

private fun carPark(
    id: String,
    name: String,
    district: String,
    place: GeoPoint,
    rates: List<ParkingRate>,
    free: Int? = null,
) = CarParkNow(
    carPark = CarPark(id, name, "$name s/n", place, district, rates, hours),
    freeSpaces = free?.let { FreeSpaces(it, Instant.parse("2026-12-27T15:35:10Z")) },
    ratesFrom = copyDay,
)
