package com.vxmad.transport.core.common.parking

import com.vxmad.transport.core.common.Money

/** What a [ParkingRate] is the price of. */
enum class RateUnit {
    /** Of each minute of the range. The ranges add up. */
    PER_MINUTE,

    /** Of the whole stay, if it ends in the range. */
    TOTAL,
}

/** What it costs to park between two minutes of the stay, both included. */
data class ParkingRate(val fromMinute: Int, val toMinute: Int, val price: Money, val unit: RateUnit) {
    /** Some car parks ask for a price to enter, and then for each minute. */
    val isEntryFee get() = unit == RateUnit.TOTAL && toMinute <= 1
}

/** Whether two of them say different things about the same minutes, so that nobody can know what it costs. */
fun List<ParkingRate>.areContradictory(): Boolean =
    sortedBy { it.fromMinute }.zipWithNext().any { (first, second) -> second.fromMinute < first.toMinute }

/** What a stay of so many [minutes] costs. Null if the rates do not say it. */
fun List<ParkingRate>.costOf(minutes: Int): Money? {
    val maximum = filter { it.unit == RateUnit.TOTAL && !it.isEntryFee }.minOfOrNull { it.price }
    return sumUntil(minutes)?.takeUnless { areContradictory() }?.let { minOf(it, maximum ?: it) }
}

private fun List<ParkingRate>.sumUntil(minutes: Int): Money? {
    var total: Money? = Money.ZERO
    var covered = 0
    for (rate in sortedBy { it.fromMinute }) {
        if (total == null || covered >= minutes) break
        total = rate.addTo(total, covered, minutes)
        covered = rate.toMinute
    }
    return total?.takeIf { covered >= minutes }
}

/** The cost of a stay after this range, if the ranges before it cost [total] and end at the minute [covered]. */
private fun ParkingRate.addTo(total: Money, covered: Int, minutes: Int): Money? = when {
    // Nobody knows what the minutes before this range cost.
    fromMinute > covered + 1 -> null

    isEntryFee -> total + price

    unit == RateUnit.PER_MINUTE -> total + price * (minOf(minutes, toMinute) - covered)

    // Without cheaper ranges before, it is the price of the longest stay, and not of a short one.
    covered > 0 || minutes == toMinute -> price

    else -> null
}
