package com.vxmad.transport.tools.feeds

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.parking.CarPark
import com.vxmad.transport.core.common.parking.CarParkDetails
import com.vxmad.transport.core.network.parking.ListedCarPark

/** The service does not say the district. These are from the list of public car parks (F18b), or from their place. */
private val districts: Map<String, String> = mapOf(
    "Centro" to listOf(
        15, 41, 53, 64, 67, 68, 71, 72, 73, 74, 75, 76, 77, 78, 79, 81, 82, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 94,
        95, 96, 97, 98, 101,
    ),
    "Barajas" to listOf(21),
    "Chamartín" to listOf(5, 16, 45, 51, 61),
    "Chamberí" to listOf(12, 99, 100),
    "Ciudad Lineal" to listOf(3, 44),
    "Fuencarral-El Pardo" to listOf(102),
    "Hortaleza" to listOf(103),
    "Latina" to listOf(7),
    "Moncloa-Aravaca" to listOf(6, 63),
    "Moratalaz" to listOf(4),
    "Retiro" to listOf(23, 35, 47),
    "Salamanca" to listOf(9, 25, 26, 36, 39, 40, 42, 43, 58, 60, 62, 80),
    "San Blas-Canillejas" to listOf(31),
    "Tetuán" to listOf(10, 18, 22, 28, 29, 30, 33),
).flatMap { (district, ids) -> ids.map { it.toString() to district } }.toMap()

/** They are in the service twice. These are the old names of 71 (Pedro Zerolo) and 87 (Mostenses). */
private val repeated = setOf("11", "50")

/** In the service they are in another street. These places are from F18b. */
private val places = mapOf(
    "43" to GeoPoint(40.424299, -3.684358),
    "45" to GeoPoint(40.444295, -3.677697),
    "84" to GeoPoint(40.415868, -3.706896),
)

/** The service gives them with broken letters. */
private val addresses = mapOf("63" to "Calle del Marqués de Urquijo")

/** The car parks of the service as the app wants them. [detailsOf] gives those of the one with that id. */
internal fun correctedCarParks(listed: List<ListedCarPark>, detailsOf: (String) -> CarParkDetails): List<CarPark> =
    listed.filter { it.id !in repeated }.map {
        val details = detailsOf(it.id)
        CarPark(
            id = it.id,
            name = it.name,
            address = addresses[it.id] ?: it.address,
            place = places[it.id] ?: it.place,
            district = districts[it.id]
                ?: throw FeedException("write the district of car park ${it.id} (${it.name}) in CarParkCorrections.kt"),
            rates = details.rates,
            hours = details.hours,
        )
    }
