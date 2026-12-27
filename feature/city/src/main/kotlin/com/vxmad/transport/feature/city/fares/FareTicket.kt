package com.vxmad.transport.feature.city.fares

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.common.fares.FareKind
import com.vxmad.transport.core.common.fares.FarePrice
import com.vxmad.transport.core.common.fares.FareProduct
import com.vxmad.transport.core.common.fares.FareText
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.feature.city.PriceRow
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.feature.city.priceText
import com.vxmad.transport.transit.kit.formatDate
import kotlinx.datetime.LocalDate

@get:StringRes
internal val FareKind.nameRes: Int
    get() = when (this) {
        FareKind.SINGLE -> R.string.fares_kind_single
        FareKind.TRIPS -> R.string.fares_kind_trips
        FareKind.PASS -> R.string.fares_kind_pass
        FareKind.TOURIST -> R.string.fares_kind_tourist
        FareKind.SUPPLEMENT -> R.string.fares_kind_supplement
    }

/** In the language of the rest of the screen, which is not always the first one of the phone. */
@Composable
internal fun fareText(text: FareText): String =
    if (stringResource(R.string.fares_language) == "en") text.en else text.es

/** A ticket with its prices of the [day] and the ones that are known for later. */
@Composable
internal fun FareTicket(product: FareProduct, day: LocalDate, modifier: Modifier = Modifier, hasNote: Boolean = true) {
    val rows = product.pricesFrom(day).map { rowName(it, day) to amount(it) }
    // A ticket with only one price has it next to its name.
    val main = rows.firstOrNull { (name, _) -> name == null }
    Column(
        modifier = modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
    ) {
        val name = fareText(product.name)
        if (main == null) Text(name, style = MaterialTheme.typography.titleMedium) else PriceRow(name, main.second)
        product.note?.takeIf { hasNote }?.let {
            Text(
                text = fareText(it),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        rows.forEach { (rowName, price) -> if (rowName != null) PriceRow(rowName, price) }
    }
}

/** What the price is of and, if it has not started, since when. Null if there is nothing to say. */
@Composable
private fun rowName(price: FarePrice, day: LocalDate): String? {
    val label = price.label?.let { fareText(it) }
    val start = price.starts?.takeIf { it > day } ?: return label
    val date = formatDate(start)
    return if (label == null) {
        stringResource(R.string.fares_from, date)
    } else {
        stringResource(R.string.fares_label_from, label, date)
    }
}

@Composable
private fun amount(price: FarePrice): String {
    val upTo = price.upTo
    return when {
        upTo != null -> stringResource(R.string.fares_range, priceText(price.price), priceText(upTo))
        price.price == Money.ZERO -> stringResource(R.string.fares_free)
        else -> priceText(price.price)
    }
}
