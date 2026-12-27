package com.vxmad.transport.feature.city.weather

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.SkyCondition
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.AttributionLinks
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import com.vxmad.transport.transit.kit.R as KitR

private const val HOUR_COUNT = 12

private const val SOURCE_URL = "https://open-meteo.com/"

/** Credits Open-Meteo, as [com.vxmad.transport.transit.kit.DataAttribution]. */
@Composable
fun WeatherAttribution() {
    AttributionLinks(listOf(stringResource(R.string.weather_attribution) to SOURCE_URL))
}

internal fun nextHours(state: WeatherState.Loaded): List<HourWeather> = state.forecast.hoursAfter(state.at, HOUR_COUNT)

/** The day after today in Madrid, wherever the phone is. */
internal fun tomorrowOf(state: WeatherState.Loaded): LocalDate =
    state.at.toLocalDateTime(madridTimeZone).date.plus(1, DateTimeUnit.DAY)

@Composable
internal fun degrees(temperature: Double): String = stringResource(R.string.weather_degrees, temperature.roundToInt())

@get:StringRes
internal val SkyCondition.nameRes: Int
    get() = when (this) {
        SkyCondition.CLEAR -> R.string.weather_clear
        SkyCondition.PARTLY_CLOUDY -> R.string.weather_partly_cloudy
        SkyCondition.OVERCAST -> R.string.weather_overcast
        SkyCondition.FOG -> R.string.weather_fog
        SkyCondition.DRIZZLE -> R.string.weather_drizzle
        SkyCondition.RAIN -> R.string.weather_rainy
        SkyCondition.SNOW -> R.string.weather_snow
        SkyCondition.STORM -> R.string.weather_storm
    }

/** At night there is no sun in it. */
@DrawableRes
internal fun SkyCondition.icon(isDaylight: Boolean): Int = when (this) {
    SkyCondition.CLEAR -> if (isDaylight) R.drawable.city_ic_sun else KitR.drawable.kit_ic_night
    SkyCondition.PARTLY_CLOUDY -> if (isDaylight) R.drawable.city_ic_sun_cloud else R.drawable.city_ic_cloud
    SkyCondition.OVERCAST -> R.drawable.city_ic_cloud
    SkyCondition.FOG -> R.drawable.city_ic_fog
    SkyCondition.DRIZZLE, SkyCondition.RAIN -> R.drawable.city_ic_rain
    SkyCondition.SNOW -> R.drawable.city_ic_snow
    SkyCondition.STORM -> R.drawable.city_ic_storm
}
