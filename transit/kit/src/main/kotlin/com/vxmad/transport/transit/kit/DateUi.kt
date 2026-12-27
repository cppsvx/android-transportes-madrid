package com.vxmad.transport.transit.kit

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlin.time.Instant

private val noon = LocalTime(12, 0)

/** When something was updated, as the phone writes dates and in its time zone. */
@Composable
fun formatDateAndTime(time: Instant): String = DateUtils.formatDateTime(
    LocalContext.current,
    time.toEpochMilliseconds(),
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
)

/** A day of the timetable with its day of the week, such as "Monday, December 28". */
@Composable
fun formatDay(day: LocalDate): String =
    format(day, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_NO_YEAR)

/** A day with its year, such as "December 27, 2026", for what can be from another year. */
@Composable
fun formatDate(day: LocalDate): String = format(day, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR)

@Composable
private fun format(day: LocalDate, flags: Int): String = DateUtils.formatDateTime(
    LocalContext.current,
    // DateUtils uses the time zone of the phone, so the instant has to be of that day there.
    day.atTime(noon).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds(),
    flags,
)
