@file:Suppress("MagicNumber")

package com.vxmad.transport.feature.city.weather

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.DayWeather
import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.SkyCondition
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.WeatherForecast
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.common.weather.madrid
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

internal val previewTown = Town("Toledo", GeoPoint(39.858, -4.023), madrid.timeZone)

/** For the previews and the tests: a day of December at 17:30 in Toledo, with all the kinds of sky. */
internal fun previewWeather(): WeatherState.Loaded {
    val now = Instant.parse("2026-12-27T16:30:00Z")
    val firstHour = Instant.parse("2026-12-27T16:00:00Z")
    val skies = listOf(SkyCondition.PARTLY_CLOUDY, SkyCondition.RAIN) + SkyCondition.entries
    return WeatherState.Loaded(
        town = previewTown,
        forecast = WeatherForecast(
            now = HourWeather(now, 12.4, SkyCondition.PARTLY_CLOUDY, isDaylight = true, rainChance = null),
            hours = skies.mapIndexed { index, sky ->
                val rainChance = index * 60 % 100
                HourWeather(firstHour + index.hours, 12.0 - index, sky, isDaylight = index < 2, rainChance)
            },
            days = listOf(
                DayWeather(LocalDate(2026, 12, 27), 3.0, 13.0, SkyCondition.RAIN, 60),
                DayWeather(LocalDate(2026, 12, 28), -1.2, 9.4, SkyCondition.FOG, 5),
                DayWeather(LocalDate(2026, 12, 29), 0.0, 10.0, SkyCondition.CLEAR, 0),
            ),
        ),
        at = now,
    )
}
