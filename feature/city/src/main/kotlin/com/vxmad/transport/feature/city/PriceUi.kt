package com.vxmad.transport.feature.city

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.vxmad.transport.core.common.Money
import com.vxmad.transport.core.designsystem.theme.Spacing
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency

private const val CENTS = 2

/** A price as the phone writes them, such as "2,33 €" or "€2.33". It rounds, unless there are more [decimals]. */
@Composable
internal fun priceText(price: Money, decimals: Int = CENTS): String {
    val format = NumberFormat.getCurrencyInstance(LocalConfiguration.current.locales[0]).apply {
        currency = Currency.getInstance("EUR")
        minimumFractionDigits = CENTS
        maximumFractionDigits = decimals
        roundingMode = RoundingMode.HALF_UP
    }
    return format.format(price.toBigDecimal())
}

/** What costs a price, and the price. TalkBack reads them together. */
@Composable
internal fun PriceRow(name: String, price: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(price, textAlign = TextAlign.End, style = MaterialTheme.typography.bodyLarge)
    }
}
