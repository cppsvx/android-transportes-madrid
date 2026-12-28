package com.vxmad.transport.core.network.weather

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.TownPlaces
import com.vxmad.transport.core.common.weather.Towns
import com.vxmad.transport.core.common.weather.madrid
import kotlinx.datetime.TimeZone

/** `./gradlew :tools:feeds:towns` writes it. */
private const val TOWNS_OF_THE_APP = "/weather/towns.tsv"

/** Inside the app, so that nobody has to be asked in which town the user is. It blocks. */
fun townsOfTheApp(): Towns {
    val file = checkNotNull(Towns::class.java.getResourceAsStream(TOWNS_OF_THE_APP)) { TOWNS_OF_THE_APP }
    return townsFromText(file.use { it.readBytes().decodeToString() })
}

/** A line for each town: its name, its centre, its time zone if it is not that of Madrid, and its districts. */
fun Towns.toText(): String = all.joinToString("") { (town, districts) ->
    val zone = town.timeZone.takeIf { it != madrid.timeZone }?.id.orEmpty()
    listOf(town.name, town.centre.toText(), zone, districts.joinToString(";") { it.toText() })
        .joinToString("\t", postfix = "\n")
}

fun townsFromText(text: String): Towns {
    // Most of the towns share the zone.
    val zones = mutableMapOf("" to madrid.timeZone)
    return Towns(
        text.lineSequence().filter { it.isNotEmpty() }.map { line ->
            val (name, centre, zone, districts) = line.split('\t')
            TownPlaces(
                town = Town(name, centre.toPoint(), zones.getOrPut(zone) { TimeZone.of(zone) }),
                districts = districts.split(';').filter { it.isNotEmpty() }.map { it.toPoint() },
            )
        }.toList(),
    )
}

private fun GeoPoint.toText() = "$latitude,$longitude"

private fun String.toPoint(): GeoPoint {
    val (latitude, longitude) = split(',')
    return GeoPoint(latitude.toDouble(), longitude.toDouble())
}
