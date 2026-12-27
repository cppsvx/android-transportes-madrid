package com.vxmad.transport.core.common.fares

import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.TransportMode
import kotlinx.datetime.LocalDate

/** A text of the fares, which are data and not resources of the app. */
data class FareText(val es: String, val en: String)

/** The kinds of ticket, in the order in which the app shows them. */
enum class FareKind {
    SINGLE,

    /** Several trips that can be of several people. */
    TRIPS,

    /** As many trips as the passenger wants for some days. */
    PASS,
    TOURIST,

    /** It is paid with another ticket, and is not one. */
    SUPPLEMENT,
}

/** An official page with fares, which somebody read on the day [checkedOn]. */
data class FareSource(
    val id: String,
    val name: FareText,
    /** Its address in each language. */
    val url: FareText,
    val checkedOn: LocalDate,
    /** The last day for which it, or the news of the operator, says the prices. Null if it does not say it. */
    val validUntil: LocalDate?,
)

/** A ticket or a pass. */
data class FareProduct(
    val id: String,
    val kind: FareKind,
    val name: FareText,
    /** Who can use it, where and until when. */
    val note: FareText?,
    /** Where it is valid, or some of its prices. */
    val modes: Set<TransportMode>,
    val source: FareSource,
    val prices: List<FarePrice>,
) {
    /** Those of the [day] and the ones that are already known for later. */
    fun pricesFrom(day: LocalDate): List<FarePrice> = prices.filter { it.ends == null || it.ends >= day }

    fun pricesOn(day: LocalDate): List<FarePrice> = pricesFrom(day).filter { it.hasStarted(day) }
}

/** [upTo] is the highest price if it depends on the trip, and then [price] is the lowest. */
data class FarePrice(
    /** What it is the price of, such as "3 zones". Null if the ticket has only one. */
    val label: FareText?,
    val price: Money,
    val upTo: Money? = null,
    /** The first day of this price, if it is not the one of now. */
    val starts: LocalDate? = null,
    /** The last day of this price, if another one comes later. */
    val ends: LocalDate? = null,
) {
    fun hasStarted(day: LocalDate) = starts == null || starts <= day
}

/** All the fares of the app. */
data class FareBook(val products: List<FareProduct>, val metro: MetroFares) {
    /** The tickets of a [mode] that have some price on the [day] or after it, by their kind. */
    fun of(mode: TransportMode, day: LocalDate): List<FareProduct> =
        products.filter { mode in it.modes && it.pricesFrom(day).isNotEmpty() }.sortedBy { it.kind }

    /** Whether the prices of some source of the [mode] ended before the [day], so they can be wrong. */
    fun isOutOfDate(mode: TransportMode, day: LocalDate): Boolean =
        products.any { mode in it.modes && it.source.validUntil?.let { last -> last < day } == true }
}
