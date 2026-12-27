@file:Suppress("MagicNumber")

package com.vxmad.transport.feature.city.fares

import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.fares.FareKind
import com.vxmad.transport.core.common.fares.FarePrice
import com.vxmad.transport.core.common.fares.FareProduct
import com.vxmad.transport.core.common.fares.FareSource
import com.vxmad.transport.core.common.fares.FareText
import com.vxmad.transport.core.common.fares.TripFares
import com.vxmad.transport.transit.kit.previewStop
import kotlinx.datetime.LocalDate

private val today = LocalDate(2026, 12, 27)

private val source = FareSource(
    id = "metro",
    name = text("Metro de Madrid"),
    url = text("https://www.metromadrid.es"),
    checkedOn = today,
    validUntil = null,
)

/** A trip between two zones, and some tickets. For previews. */
internal fun previewFares(): FaresUiState {
    val single = ticket(
        FareKind.SINGLE,
        "Sencillo, zona A",
        FarePrice(null, Money.ofCents(150), upTo = Money.ofCents(200), ends = LocalDate(2026, 12, 31)),
        FarePrice(null, Money.ofCents(150), starts = LocalDate(2027, 1, 1)),
    )
    val combined = ticket(FareKind.SINGLE, "Sencillo Combinado", FarePrice(null, Money.ofCents(300)))
    val pass = ticket(
        FareKind.PASS,
        "Abono 30 días",
        FarePrice(text("Zona A"), Money.ofCents(3270)),
        FarePrice(text("Zona B1"), Money.ofCents(3820)),
    )
    return FaresUiState(
        mode = TransportMode.METRO,
        day = today,
        products = listOf(single, combined, pass),
        isOutOfDate = false,
        trip = FareTripUi(
            origin = previewStop(TransportMode.METRO, "Sol"),
            destination = previewStop(TransportMode.METRO, "La Granja"),
            fares = TripFares(listOf(combined), supplement = null),
        ),
    )
}

private fun ticket(kind: FareKind, name: String, vararg prices: FarePrice) = FareProduct(
    id = name,
    kind = kind,
    name = text(name),
    note = text("Metro en la zona A y metro ligero ML1. Se usa el día de la compra."),
    modes = setOf(TransportMode.METRO),
    source = source,
    prices = prices.toList(),
)

private fun text(text: String) = FareText(text, text)
