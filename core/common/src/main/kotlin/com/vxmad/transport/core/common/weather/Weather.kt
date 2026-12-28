package com.vxmad.transport.core.common.weather

import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** From the best one to the worst one. */
enum class SkyCondition { CLEAR, PARTLY_CLOUDY, OVERCAST, FOG, DRIZZLE, RAIN, SNOW, STORM }

/** The weather at a moment. The temperatures are in degrees Celsius. */
data class HourWeather(
    val time: Instant,
    val temperature: Double,
    /** Null if the source does not say it, or says something new. */
    val sky: SkyCondition?,
    val isDaylight: Boolean,
    /** From 0 to 100. Null if the source does not say it. */
    val rainChance: Int?,
)

/** The summary of a day. */
data class DayWeather(
    val day: LocalDate,
    val minimum: Double,
    val maximum: Double,
    /** The worst one of the day. */
    val sky: SkyCondition?,
    /** The highest one of the day, as in [HourWeather]. */
    val rainChance: Int?,
)

/** Both lists are in order. */
data class WeatherForecast(val now: HourWeather, val hours: List<HourWeather>, val days: List<DayWeather>) {
    fun hoursAfter(time: Instant, count: Int): List<HourWeather> =
        hours.asSequence().filter { it.time > time }.take(count).toList()

    fun day(day: LocalDate): DayWeather? = days.find { it.day == day }
}

sealed interface WeatherState {
    /** Null while it is not known in which one the user is. */
    val town: Town?

    data class Loading(override val town: Town?) : WeatherState

    /** There is no connection, and no recent forecast either. */
    data class Unavailable(override val town: Town) : WeatherState

    /** [at] is the moment to know which hours are the next ones, and which day is tomorrow. */
    data class Loaded(override val town: Town, val forecast: WeatherForecast, val at: Instant) : WeatherState
}
