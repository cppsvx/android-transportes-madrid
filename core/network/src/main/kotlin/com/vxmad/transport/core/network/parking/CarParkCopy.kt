package com.vxmad.transport.core.network.parking

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.parking.CarPark
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** `./gradlew :tools:feeds:carParks` writes it. */
private const val COPY_OF_THE_APP = "/parking/car_parks.json"

private val json = Json { prettyPrint = true }

/**
 * The car parks and their rates as they were on a day. The app has one inside, because the service refuses who
 * asks for all of them.
 */
data class CarParkCopy(val checkedOn: LocalDate, val carParks: List<CarPark>) {
    fun toJson(): String = json.encodeToString(SavedCopy(checkedOn, carParks.map { it.toSaved() }))

    companion object {
        fun fromJson(text: String): CarParkCopy {
            val saved = json.decodeFromString<SavedCopy>(text)
            return CarParkCopy(saved.checkedOn, saved.carParks.map { it.toCarPark() })
        }

        /** It blocks. */
        fun ofTheApp(): CarParkCopy {
            val file = checkNotNull(CarParkCopy::class.java.getResourceAsStream(COPY_OF_THE_APP)) { COPY_OF_THE_APP }
            return fromJson(file.use { it.readBytes().decodeToString() })
        }
    }
}

@Serializable
private data class SavedCopy(val checkedOn: LocalDate, val carParks: List<SavedCarPark>)

@Serializable
private data class SavedCarPark(
    val id: String,
    val name: String,
    val address: String? = null,
    val district: String,
    val latitude: Double,
    val longitude: Double,
    val rates: List<SavedRate> = emptyList(),
)

/** [price] is a text, so that nobody reads it as a floating-point number. */
@Serializable
private data class SavedRate(val from: Int, val to: Int, val price: String, val unit: RateUnit)

private fun CarPark.toSaved() = SavedCarPark(
    id = id,
    name = name,
    address = address,
    district = district,
    latitude = place.latitude,
    longitude = place.longitude,
    rates = rates.map { SavedRate(it.fromMinute, it.toMinute, it.price.toBigDecimal().toPlainString(), it.unit) },
)

private fun SavedCarPark.toCarPark() = CarPark(
    id = id,
    name = name,
    address = address,
    place = GeoPoint(latitude, longitude),
    district = district,
    rates = rates.map { ParkingRate(it.from, it.to, requireNotNull(Money.parse(it.price)) { it.price }, it.unit) },
)
