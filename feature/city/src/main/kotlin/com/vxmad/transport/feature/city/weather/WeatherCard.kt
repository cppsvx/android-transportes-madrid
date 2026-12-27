package com.vxmad.transport.feature.city.weather

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.weather.DayWeather
import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.AttributionLinks
import com.vxmad.transport.transit.kit.toClock
import org.koin.androidx.compose.koinViewModel
import com.vxmad.transport.core.designsystem.R as DesignR

private const val SOURCE_URL = "https://open-meteo.com/"

/** The weather in the centre of Madrid: now, the next hours and tomorrow. */
@Composable
fun WeatherCard(modifier: Modifier = Modifier, viewModel: WeatherViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    WeatherCard(state, onRetry = viewModel::retry, modifier = modifier)
}

@Composable
internal fun WeatherCard(state: WeatherState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.medium, vertical = Spacing.small),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            Text(
                text = stringResource(R.string.weather_title),
                modifier = Modifier
                    .padding(start = Spacing.medium, top = Spacing.medium, end = Spacing.medium)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            when (state) {
                WeatherState.Loading -> Message(stringResource(R.string.weather_searching))
                WeatherState.Unavailable -> Unavailable(onRetry)
                is WeatherState.Loaded -> Forecast(state)
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(Spacing.medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Not a warning: the rest of Home works without the weather. */
@Composable
private fun Unavailable(onRetry: () -> Unit) {
    Message(stringResource(R.string.weather_unavailable))
    TextButton(onClick = onRetry, modifier = Modifier.padding(start = Spacing.small, bottom = Spacing.small)) {
        Text(stringResource(DesignR.string.designsystem_retry))
    }
}

@Composable
private fun Forecast(state: WeatherState.Loaded) {
    Now(state.forecast.now)
    NextHours(nextHours(state))
    state.forecast.day(tomorrowOf(state))?.let { Tomorrow(it) }
    AttributionLinks(listOf(stringResource(R.string.weather_attribution) to SOURCE_URL))
}

/** The sky goes below the temperature if the text is large. */
@Composable
private fun Now(now: HourWeather) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.medium)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        now.sky?.let { Icon(painterResource(it.icon(now.isDaylight)), contentDescription = null, Modifier.size(40.dp)) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = degrees(now.temperature), style = MaterialTheme.typography.headlineMedium)
            Column {
                now.sky?.let { Text(stringResource(it.nameRes), style = MaterialTheme.typography.bodyLarge) }
                SecondaryText(stringResource(R.string.weather_updated, now.time.toClock()))
            }
        }
    }
}

@Composable
private fun NextHours(hours: List<HourWeather>) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.large),
    ) {
        hours.forEach { Hour(it) }
    }
}

@Composable
private fun Hour(hour: HourWeather) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
    ) {
        SecondaryText(hour.time.toClock())
        hour.sky?.let { Icon(painterResource(it.icon(hour.isDaylight)), stringResource(it.nameRes)) }
        Text(text = degrees(hour.temperature), style = MaterialTheme.typography.bodyLarge)
        hour.rainChance?.let { chance ->
            // A percentage alone does not say of what it is.
            val spoken = stringResource(R.string.weather_rain, chance)
            SecondaryText(
                text = stringResource(R.string.weather_percentage, chance),
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
    }
}

@Composable
private fun Tomorrow(day: DayWeather) {
    val temperatures = stringResource(R.string.weather_range, degrees(day.minimum), degrees(day.maximum))
    val sky = day.sky?.let { stringResource(it.nameRes) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.medium, top = Spacing.medium, end = Spacing.medium)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(text = stringResource(R.string.weather_tomorrow), style = MaterialTheme.typography.titleSmall)
        Text(text = listOfNotNull(temperatures, sky).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        day.rainChance?.let { SecondaryText(stringResource(R.string.weather_rain, it)) }
    }
}

@Composable
private fun SecondaryText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@ThemePreviews
@Composable
private fun WeatherCardPreview() {
    TransporteMadridTheme {
        Surface {
            Column {
                listOf(previewWeather(), WeatherState.Loading, WeatherState.Unavailable).forEach {
                    WeatherCard(it, onRetry = {})
                }
            }
        }
    }
}
