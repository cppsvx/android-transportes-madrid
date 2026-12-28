package com.vxmad.transport.feature.city.weather

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.location.ListOrigin
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.NearestFirst
import com.vxmad.transport.transit.kit.location.locationProblem
import com.vxmad.transport.transit.kit.location.rememberLocation
import com.vxmad.transport.transit.kit.location.rememberLocationAccess
import com.vxmad.transport.transit.kit.location.solve
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Duration.Companion.seconds
import com.vxmad.transport.core.designsystem.R as DesignR
import com.vxmad.transport.transit.kit.R as KitR

/** Indoors the location can take very long, and until then Madrid is better than nothing. */
private val searchTimeout = 5.seconds

internal class WeatherActions(
    val onRetry: () -> Unit,
    val onUseLocation: () -> Unit,
    val onSolve: (LocationProblem) -> Unit,
)

/** The weather in the town of the user, or in Madrid if it is not known: now, the next hours and tomorrow. */
@Composable
fun WeatherScreen(modifier: Modifier = Modifier, viewModel: WeatherViewModel = koinViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val access = rememberLocationAccess()
    val location = rememberLocation(access.permission, isNeeded = true)
    val place = (location as? LocationState.Found)?.location?.place
    val canBeFound = access.permission.isGranted && location != LocationState.Disabled
    LaunchedEffect(place, canBeFound) {
        if (place != null) {
            viewModel.lookFrom(place)
        } else {
            if (canBeFound) delay(searchTimeout)
            viewModel.lookAtMadrid()
        }
    }

    WeatherContent(
        state = state,
        origin = ListOrigin(place, locationProblem(access, location), canAsk = !access.permission.isGranted),
        actions = WeatherActions(viewModel::retry, onUseLocation = access.request, onSolve = context::solve),
        modifier = modifier,
    )
}

@Composable
internal fun WeatherContent(
    state: WeatherState,
    origin: ListOrigin,
    actions: WeatherActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = Spacing.medium),
    ) {
        Title(state.town)
        if (origin.canAsk && origin.problem == null) Message(stringResource(R.string.weather_ask))
        NearestFirst(
            askText = stringResource(KitR.string.kit_nearby_use_location),
            origin = origin,
            onAsk = actions.onUseLocation,
            onSolve = actions.onSolve,
        )
        when (state) {
            is WeatherState.Loading -> {
                val isLocating = state.town == null
                val textRes = if (isLocating) KitR.string.kit_location_searching else R.string.weather_searching
                Message(stringResource(textRes))
            }

            is WeatherState.Unavailable -> Unavailable(actions.onRetry)

            is WeatherState.Loaded -> Forecast(state)
        }
    }
}

@Composable
private fun Title(town: Town?) {
    Text(
        text = town?.let { stringResource(R.string.weather_title, it.name) } ?: stringResource(R.string.weather_name),
        modifier = Modifier
            .padding(horizontal = Spacing.medium)
            .semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
    )
}

@Composable
private fun Message(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Not a warning: the rest of the app works without the weather. */
@Composable
private fun Unavailable(onRetry: () -> Unit) {
    Message(stringResource(R.string.weather_unavailable))
    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = Spacing.small)) {
        Text(stringResource(DesignR.string.designsystem_retry))
    }
}

@ThemePreviews
@Composable
private fun WeatherContentPreview() = WeatherPreview(ListOrigin(place = previewTown.centre))

@ThemePreviews
@Composable
private fun WeatherWithoutLocationPreview() = WeatherPreview(ListOrigin(canAsk = true))

@Composable
private fun WeatherPreview(origin: ListOrigin) {
    TransporteMadridTheme {
        Surface { WeatherContent(previewWeather(), origin, WeatherActions({}, {}, {})) }
    }
}
