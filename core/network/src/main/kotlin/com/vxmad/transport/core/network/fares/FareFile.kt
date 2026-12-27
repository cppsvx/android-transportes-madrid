package com.vxmad.transport.core.network.fares

import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.fares.FareBook
import com.vxmad.transport.core.common.fares.FareKind
import com.vxmad.transport.core.common.fares.FarePrice
import com.vxmad.transport.core.common.fares.FareProduct
import com.vxmad.transport.core.common.fares.FareSource
import com.vxmad.transport.core.common.fares.FareText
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
private class FareFile(val sources: List<SavedSource>, val products: List<SavedProduct>) {
    fun toFareBook(): FareBook {
        val sourceOf = sources.associate { it.id to it.toSource() }
        return FareBook(products.map { it.toProduct(sourceOf.getValue(it.source)) })
    }
}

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
