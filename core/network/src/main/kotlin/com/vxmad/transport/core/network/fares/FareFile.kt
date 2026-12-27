package com.vxmad.transport.core.network.fares

import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.fares.FareBook
import com.vxmad.transport.core.common.fares.FareKind
import com.vxmad.transport.core.common.fares.FarePrice
import com.vxmad.transport.core.common.fares.FareProduct
import com.vxmad.transport.core.common.fares.FareSource
import com.vxmad.transport.core.common.fares.FareText
import com.vxmad.transport.core.common.fares.MetroFares
import com.vxmad.transport.core.common.fares.MetroNetworkFares
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** People write it, from the official pages. docs/DATA_SOURCES.md (F19) says how. */
private const val FARES_OF_THE_APP = "/fares/fares.json"

/** The fares that the app has inside. It blocks. */
fun faresOfTheApp(): FareBook {
    val file = checkNotNull(FareFile::class.java.getResourceAsStream(FARES_OF_THE_APP)) { FARES_OF_THE_APP }
    return Json.decodeFromString<FareFile>(file.use { it.readBytes().decodeToString() }).toFareBook()
}

@Serializable
private class FareFile(val sources: List<SavedSource>, val products: List<SavedProduct>, val metro: SavedMetro) {
    fun toFareBook(): FareBook {
        val sourceOf = sources.associate { it.id to it.toSource() }
        val fares = products.map { it.toProduct(sourceOf.getValue(it.source)) }
        return FareBook(fares, metro.toMetroFares(fares.associateBy { it.id }))
    }
}

/** The stations have the identifiers of CRTM, and the tickets those of the products. */
@Serializable
private class SavedMetro(
    val networks: List<SavedNetwork>,
    val alsoInZoneA: Set<String>,
    val zoneATickets: List<String>,
    val combinedTickets: List<String>,
    val airportStations: Set<String>,
    val airportSupplement: String,
) {
    fun toMetroFares(products: Map<String, FareProduct>) = MetroFares(
        networks = networks.map { MetroNetworkFares(it.stations, it.tickets.map(products::getValue)) },
        alsoInZoneA = alsoInZoneA,
        zoneA = zoneATickets.map(products::getValue),
        combined = combinedTickets.map(products::getValue),
        airportStations = airportStations,
        airportSupplement = products.getValue(airportSupplement),
    )
}

/** The [name] is only for the people who read the file. */
@Serializable
private class SavedNetwork(val name: String, val stations: Set<String>, val tickets: List<String>)

@Serializable
private class SavedText(val es: String, val en: String) {
    fun toText() = FareText(es, en)
}

@Serializable
private class SavedSource(
    val id: String,
    val name: SavedText,
    val url: SavedText,
    val checkedOn: LocalDate,
    val validUntil: LocalDate? = null,
) {
    fun toSource() = FareSource(id, name.toText(), url.toText(), checkedOn, validUntil)
}

@Serializable
private class SavedProduct(
    val id: String,
    val kind: FareKind,
    val name: SavedText,
    val note: SavedText? = null,
    val modes: Set<TransportMode>,
    val source: String,
    val prices: List<SavedPrice>,
) {
    fun toProduct(source: FareSource) =
        FareProduct(id, kind, name.toText(), note?.toText(), modes, source, prices.map { it.toPrice() })
}

/** The prices are texts, so that nobody reads them as floating-point numbers. */
@Serializable
private class SavedPrice(
    val label: SavedText? = null,
    val price: String,
    val upTo: String? = null,
    val starts: LocalDate? = null,
    val ends: LocalDate? = null,
) {
    fun toPrice() = FarePrice(label?.toText(), price.toMoney(), upTo?.toMoney(), starts, ends)

    private fun String.toMoney() = requireNotNull(Money.parse(this)) { this }
}
