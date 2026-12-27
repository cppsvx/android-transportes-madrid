package com.vxmad.transport.core.common

import java.math.BigDecimal
import java.math.RoundingMode

private const val DECIMALS = 4
private const val PER_CENT = 100L

/** Euros. They are whole ten-thousandths, because the prices of a minute are so small, and never floating point. */
@JvmInline
value class Money private constructor(private val tenThousandths: Long) : Comparable<Money> {
    operator fun plus(other: Money) = Money(tenThousandths + other.tenThousandths)

    operator fun times(count: Int) = Money(tenThousandths * count)

    override fun compareTo(other: Money) = tenThousandths.compareTo(other.tenThousandths)

    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(tenThousandths, DECIMALS)

    companion object {
        val ZERO = Money(0)

        fun ofCents(cents: Long) = Money(cents * PER_CENT)

        /** Null if [text] is not a price, such as "3.25". */
        fun parse(text: String): Money? = text.trim().toBigDecimalOrNull()
            ?.takeIf { it.signum() >= 0 }
            ?.let { Money(it.setScale(DECIMALS, RoundingMode.HALF_UP).unscaledValue().toLong()) }
    }
}
