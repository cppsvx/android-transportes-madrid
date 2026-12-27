package com.vxmad.transport.feature.city.parking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.core.common.parking.OpeningHours
import com.vxmad.transport.core.common.parking.ParkingRate
import com.vxmad.transport.core.common.parking.RateUnit
import com.vxmad.transport.core.common.parking.areContradictory
import com.vxmad.transport.core.common.parking.costOf
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.feature.city.PriceRow
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.feature.city.priceText
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.toJavaDayOfWeek
import java.time.format.TextStyle

private const val MINUTES_PER_HOUR = 60

/** The prices of a minute have four. */
private const val RATE_DECIMALS = 4

/** The stays with a price in the app: half an hour, one, two and four hours, and a day. */
private val stays = listOf(30, 60, 120, 240, 1440)

/** What some stays cost, and the rates that they come from. */
@Composable
internal fun RatesTable(rates: List<ParkingRate>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        if (rates.isEmpty() || rates.areContradictory()) {
            Text(ratesSummary(rates), style = MaterialTheme.typography.bodyLarge)
            return@Column
        }
        val costs = stays.mapNotNull { stay -> rates.costOf(stay)?.let { stay to it } }
        if (costs.isNotEmpty()) Heading(stringResource(R.string.parking_costs))
        costs.forEach { (stay, cost) -> PriceRow(stayText(stay), priceText(cost)) }

        Heading(stringResource(R.string.parking_rates))
        val before = listOf(null) + rates
        rates.zip(before) { rate, previous -> PriceRow(rangeText(rate, previous), rateText(rate)) }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun rangeText(rate: ParkingRate, previous: ParkingRate?): String {
    val hasGap = rate.fromMinute > (previous?.toMinute ?: 0) + 1
    return when {
        rate.isEntryFee -> stringResource(R.string.parking_rate_entry)
        hasGap -> stringResource(R.string.parking_rate_range, stayText(rate.fromMinute), stayText(rate.toMinute))
        else -> stringResource(R.string.parking_rate_until, stayText(rate.toMinute))
    }
}

@Composable
private fun rateText(rate: ParkingRate): String = when {
    rate.isEntryFee -> priceText(rate.price)

    rate.unit == RateUnit.PER_MINUTE ->
        stringResource(R.string.parking_rate_per_minute, priceText(rate.price, RATE_DECIMALS))

    else -> stringResource(R.string.parking_rate_total, priceText(rate.price))
}

/** Such as "1 h 30 min". */
@Composable
private fun stayText(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> stringResource(R.string.parking_minutes, rest)
        rest == 0 -> stringResource(R.string.parking_hours, hours)
        else -> stringResource(R.string.parking_hours_minutes, hours, rest)
    }
}

@Composable
internal fun hoursText(hours: OpeningHours): String {
    val days = when (hours.days) {
        DayOfWeek.entries.toSet() -> stringResource(R.string.parking_every_day)
        weekdays -> stringResource(R.string.parking_weekdays)
        else -> namesOf(hours.days)
    }
    return if (hours.isAllDay) {
        stringResource(R.string.parking_open_all_day, days)
    } else {
        stringResource(R.string.parking_open, days, "${hours.opens}", "${hours.closes}")
    }
}

private val weekdays = DayOfWeek.entries.toSet() - DayOfWeek.SATURDAY - DayOfWeek.SUNDAY

@Composable
private fun namesOf(days: Set<DayOfWeek>): String {
    val locale = LocalConfiguration.current.locales[0]
    return days.sorted()
        .joinToString { it.toJavaDayOfWeek().getDisplayName(TextStyle.FULL, locale) }
        .replaceFirstChar { it.titlecase(locale) }
}
