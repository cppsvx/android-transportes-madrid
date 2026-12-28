package com.vxmad.transport.feature.city.weather

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.weather.DayWeather
import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.feature.city.R
import kotlinx.datetime.TimeZone

/** So that the temperatures of all the hours are in a column, and their chances of rain in another one. */
private val columnWidth = 48.dp

@Composable
internal fun Forecast(state: WeatherState.Loaded) {
    val timeZone = state.town.timeZone
    Now(state.forecast.now, timeZone)
    val hours = nextHours(state)
    if (hours.isNotEmpty()) HoursHeader(hasRain = hours.any { it.rainChance != null })
    hours.forEach { Hour(it, timeZone) }
    state.forecast.day(tomorrowOf(state))?.let { Tomorrow(it) }
}

/** The sky goes below the temperature if the text is large. */
@Composable
private fun Now(now: HourWeather, timeZone: TimeZone) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.medium)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkyIcon(now, Modifier.size(40.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = degrees(now.temperature), style = MaterialTheme.typography.headlineMedium)
            Column {
                now.sky?.let { Text(stringResource(it.nameRes), style = MaterialTheme.typography.bodyLarge) }
                SecondaryText(stringResource(R.string.weather_updated, now.time.toClock(timeZone)))
            }
        }
    }
}

/** Its labels have the widths and the gaps of the columns of [Hour], to be right above them. */
@Composable
private fun HoursHeader(hasRain: Boolean) {
    Row(
        modifier = Modifier.padding(end = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionHeader(stringResource(R.string.weather_next_hours), Modifier.weight(1f))
        ColumnLabel(stringResource(R.string.weather_temperature_header))
        ColumnLabel(if (hasRain) stringResource(R.string.weather_rain_header) else "")
    }
}

/** TalkBack skips it: each hour already says what its numbers are. */
@Composable
private fun ColumnLabel(text: String) {
    SecondaryText(
        text = text,
        modifier = Modifier
            .widthIn(min = columnWidth)
            .semantics { hideFromAccessibility() },
        textAlign = TextAlign.End,
    )
}

@Composable
private fun Hour(hour: HourWeather, timeZone: TimeZone) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium, vertical = Spacing.small)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = hour.time.toClock(timeZone),
            modifier = Modifier.widthIn(min = columnWidth),
            style = MaterialTheme.typography.bodyLarge,
        )
        SkyIcon(hour)
        Text(
            text = hour.sky?.let { stringResource(it.nameRes) }.orEmpty(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = degrees(hour.temperature),
            modifier = Modifier.widthIn(min = columnWidth),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyLarge,
        )
        RainChance(hour.rainChance)
    }
}

/** In the colours of the drawing, not in the one of the text. The name of the sky is always next to it. */
@Composable
private fun SkyIcon(hour: HourWeather, modifier: Modifier = Modifier) {
    val sky = hour.sky ?: return
    Icon(painterResource(sky.icon(hour.isDaylight)), contentDescription = null, modifier, tint = Color.Unspecified)
}

/** Without a chance its place is empty, and the temperature stays in its column. */
@Composable
private fun RainChance(chance: Int?) {
    // A percentage alone does not say of what it is.
    val spoken = chance?.let { stringResource(R.string.weather_rain, it) }
    SecondaryText(
        text = chance?.let { stringResource(R.string.weather_percentage, it) }.orEmpty(),
        modifier = Modifier
            .widthIn(min = columnWidth)
            .semantics { if (spoken != null) contentDescription = spoken },
        textAlign = TextAlign.End,
    )
}

@Composable
private fun Tomorrow(day: DayWeather) {
    val temperatures = stringResource(R.string.weather_range, degrees(day.minimum), degrees(day.maximum))
    val sky = day.sky?.let { stringResource(it.nameRes) }
    SectionHeader(stringResource(R.string.weather_tomorrow), Modifier.padding(top = Spacing.small))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(text = listOfNotNull(temperatures, sky).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
        day.rainChance?.let { SecondaryText(stringResource(R.string.weather_rain, it)) }
    }
}

@Composable
private fun SecondaryText(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = textAlign,
        style = MaterialTheme.typography.bodySmall,
    )
}
