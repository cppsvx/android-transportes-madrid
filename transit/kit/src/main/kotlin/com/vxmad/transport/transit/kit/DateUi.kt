package com.vxmad.transport.transit.kit

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.departures.clockTime
import com.vxmad.transport.core.feeds.madridTimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale
import kotlin.time.Instant

// The parts that a date shows. The language decides their order.
private const val DATE_AND_TIME = "dMMMHHmm"
private const val DAY = "EEEEdMMMM"
private const val DATE = "yMMMMd"

/** In Spanish it is "2:59", but the clocks of the app are "02:59". */
private val hourOfOneDigit = Regex("(?<!H)H(?!H)")

/** The time on the clocks of Madrid, wherever the phone is, and always of 24 hours: "09:04". */
fun Instant.toClock(): String = clockTime(this, madridTimeZone).toString()

/** When something was updated, in Madrid, such as "Dec 27, 22:06". */
@Composable
fun formatDateAndTime(time: Instant): String =
    format(time.toLocalDateTime(madridTimeZone).toJavaLocalDateTime(), DATE_AND_TIME)

/** A day of the timetable with its day of the week, such as "Monday, December 28". */
@Composable
fun formatDay(day: LocalDate): String = format(day.toJavaLocalDate(), DAY)

/** A day with its year, such as "December 27, 2026", for what can be from another year. */
@Composable
fun formatDate(day: LocalDate): String = format(day.toJavaLocalDate(), DATE)

@Composable
private fun format(date: TemporalAccessor, parts: String): String {
    val locale = textLocale()
    val pattern = DateFormat.getBestDateTimePattern(locale, parts).replace(hourOfOneDigit, "HH")
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}

/** The one of the texts of the app. On a phone in French they are in Spanish, and the dates have to be too. */
@Composable
private fun textLocale(): Locale {
    val language = stringResource(R.string.kit_language)
    val phoneLocale = LocalConfiguration.current.locales[0]
    return if (phoneLocale.language == language) phoneLocale else Locale.forLanguageTag(language)
}
