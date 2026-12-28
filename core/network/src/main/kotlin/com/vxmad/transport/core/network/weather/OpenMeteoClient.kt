@file:Suppress("MagicNumber")

package com.vxmad.transport.core.network.weather

import com.vxmad.transport.core.common.weather.DayWeather
import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.SkyCondition
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.WeatherForecast
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.decode
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.IOException
import java.net.URLEncoder
import kotlin.time.Instant

private const val FORECAST_URL = "https://api.open-meteo.com/v1/forecast"

/** The times are instants. */
private const val WANTED = "&current=temperature_2m,weather_code,is_day" +
    "&hourly=temperature_2m,precipitation_probability,weather_code,is_day" +
    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
    "&forecast_days=3&timeformat=unixtime"

/** Reads the forecast of Open-Meteo, which needs no key. Its conditions are in docs/DATA_SOURCES.md (F20). */
class OpenMeteoClient(private val fetcher: TextFetcher) {
    /**
     * The service receives the centre of the [town], so it never knows where exactly the user is. The days are those
     * of the town. It blocks.
     */
    @Throws(IOException::class)
    fun forecast(town: Town): WeatherForecast {
        val place = "?latitude=${town.centre.latitude}&longitude=${town.centre.longitude}"
        val zone = "&timezone=" + URLEncoder.encode(town.timeZone.id, "UTF-8")
        val answer = fetcher.decode(FORECAST_URL + place + WANTED + zone, ForecastJson.serializer())
        if (!answer.isComplete) throw IOException("Open-Meteo answered with lists of different sizes")
        return WeatherForecast(answer.current.toWeather(), answer.hourly.toHours(), answer.daily.toDays(town.timeZone))
    }
}

/** What a code of the World Meteorological Organization means. Null if it is not one that Open-Meteo uses. */
internal fun skyOf(code: Int): SkyCondition? = when (code) {
    0 -> SkyCondition.CLEAR
    1, 2 -> SkyCondition.PARTLY_CLOUDY
    3 -> SkyCondition.OVERCAST
    45, 48 -> SkyCondition.FOG
    in 51..57 -> SkyCondition.DRIZZLE
    in 61..67, in 80..82 -> SkyCondition.RAIN
    in 71..77, 85, 86 -> SkyCondition.SNOW
    95, 96, 99 -> SkyCondition.STORM
    else -> null
}

@Serializable
private class ForecastJson(val current: CurrentJson, val hourly: HourlyJson, val daily: DailyJson) {
    val isComplete get() = hourly.isComplete && daily.isComplete
}

@Serializable
private class CurrentJson(
    val time: Long,
    @SerialName("temperature_2m") val temperature: Double,
    @SerialName("weather_code") val code: Int? = null,
    @SerialName("is_day") val isDay: Int,
) {
    fun toWeather() = HourWeather(
        time = Instant.fromEpochSeconds(time),
        temperature = temperature,
        sky = code?.let(::skyOf),
        isDaylight = isDay == 1,
        rainChance = null,
    )
}

/** In each position, all the lists have the same hour. */
@Serializable
private class HourlyJson(
    val time: List<Long>,
    @SerialName("temperature_2m") val temperatures: List<Double?>,
    @SerialName("precipitation_probability") val rainChances: List<Int?>,
    @SerialName("weather_code") val codes: List<Int?>,
    @SerialName("is_day") val isDay: List<Int?>,
) {
    val isComplete get() = listOf(temperatures, rainChances, codes, isDay).all { it.size == time.size }

    fun toHours() = time.indices.mapNotNull { index ->
        HourWeather(
            time = Instant.fromEpochSeconds(time[index]),
            temperature = temperatures[index] ?: return@mapNotNull null,
            sky = codes[index]?.let(::skyOf),
            isDaylight = isDay[index] != 0,
            rainChance = rainChances[index],
        )
    }
}

/** In each position, all the lists have the same day. */
@Serializable
private class DailyJson(
    val time: List<Long>,
    @SerialName("weather_code") val codes: List<Int?>,
    @SerialName("temperature_2m_max") val maximums: List<Double?>,
    @SerialName("temperature_2m_min") val minimums: List<Double?>,
    @SerialName("precipitation_probability_max") val rainChances: List<Int?>,
) {
    val isComplete get() = listOf(codes, maximums, minimums, rainChances).all { it.size == time.size }

    fun toDays(timeZone: TimeZone) = time.indices.mapNotNull { index ->
        DayWeather(
            // The time is midnight in the town.
            day = Instant.fromEpochSeconds(time[index]).toLocalDateTime(timeZone).date,
            minimum = minimums[index] ?: return@mapNotNull null,
            maximum = maximums[index] ?: return@mapNotNull null,
            sky = codes[index]?.let(::skyOf),
            rainChance = rainChances[index],
        )
    }
}
