package com.vxmad.transport.tools.feeds

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.TownPlaces
import com.vxmad.transport.core.common.weather.Towns
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.weather.toText
import kotlinx.datetime.TimeZone
import java.io.File
import java.math.RoundingMode
import java.util.zip.ZipFile

private const val GEONAMES_SPAIN = "https://download.geonames.org/export/dump/ES.zip"

// The columns of GeoNames.
private const val NAME = 1
private const val LATITUDE = 4
private const val LONGITUDE = 5
private const val KIND = 7
private const val MUNICIPALITY = 12
private const val POPULATION = 14
private const val TIME_ZONE = 17

// The kinds of place of GeoNames.
private const val MUNICIPALITY_AREA = "ADM3"
private const val TOWN = "PPL"
private const val DISTRICT = "PPLX"
private val mainTowns = setOf("PPLC", "PPLA", "PPLA2", "PPLA3")

/** About 100 metres. */
private const val DECIMALS = 3

/** "Rosario, El" is "El Rosario". A town can have two names, as in "Pinós, el/Pinoso", and each one its article. */
private val articleAtTheEnd =
    Regex("([^/ ][^/]*), (El|La|Los|Las|O|A|Os|As|Es|Sa|Els|Les|L')(?= */|$)", RegexOption.IGNORE_CASE)

/** Writes the list of towns that the app has inside, in the file of the first argument. */
fun main(args: Array<String>) {
    val zip = File.createTempFile("geonames", ".zip")
    try {
        HttpFileDownloader().download(GEONAMES_SPAIN, zip, known = null) {}
        val lines = ZipFile(zip).use { file ->
            file.getInputStream(file.getEntry("ES.txt")).bufferedReader().readLines()
        }
        val towns = townsOf(lines)
        val target = File(args.single())
        target.parentFile.mkdirs()
        target.writeText(towns.toText())
        println("${towns.all.size} towns in $target")
    } finally {
        zip.delete()
    }
}

/** One for each municipality, in the order of their official codes. */
internal fun townsOf(lines: List<String>): Towns {
    val places = lines.map { Place(it.split('\t')) }.groupBy { it.municipality }
    val areas = places.values.flatten().filter { it.kind == MUNICIPALITY_AREA }.sortedBy { it.municipality }
    return Towns(areas.map { area -> townOf(area, places.getValue(area.municipality)) })
}

/** GeoNames does not say which is the main town of all the municipalities. */
private fun townOf(area: Place, inside: List<Place>): TownPlaces {
    val towns = inside.filter { it.kind == TOWN }
    val main = inside.filter { it.kind in mainTowns }.maxByOrNull { it.population }
        ?: towns.find { it.name.equals(area.name, ignoreCase = true) }
    val centre = main ?: towns.filter { it.population > 0 }.maxByOrNull { it.population } ?: area
    return TownPlaces(
        town = Town((main ?: area).name, centre.point, TimeZone.of(centre.timeZone)),
        districts = inside.filter { it.kind == DISTRICT }.map { it.point },
    )
}

private class Place(columns: List<String>) {
    val name = columns[NAME].withArticlesFirst()
    val kind = columns[KIND]
    val municipality = columns[MUNICIPALITY]
    val population = columns[POPULATION].toLongOrNull() ?: 0
    val timeZone = columns[TIME_ZONE]
    val point = GeoPoint(columns[LATITUDE].rounded(), columns[LONGITUDE].rounded())
}

private fun String.withArticlesFirst() = articleAtTheEnd.replace(this) {
    val (name, article) = it.destructured
    article.replaceFirstChar(Char::uppercase) + (if (article.endsWith("'")) "" else " ") + name
}

private fun String.rounded() = toBigDecimal().setScale(DECIMALS, RoundingMode.HALF_UP).toDouble()
