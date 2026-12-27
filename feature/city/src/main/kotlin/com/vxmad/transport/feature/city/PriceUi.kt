package com.vxmad.transport.feature.city

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import com.vxmad.transport.core.common.Money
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
