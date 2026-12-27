package com.vxmad.transport.core.map

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraUpdate
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap

/** The space around a line, so that its ends are not under the credits. */
internal val linePadding = 48.dp

/** That space is never more than this part of the map, which can be only a strip. */
private const val MAX_PADDING_PART = 6

/** The smallest area with all the [stops] and paths, or null if they are not in two places at least. */
internal fun LinePaths.boundsWith(stops: List<Stop>): LatLngBounds? {
    val places = stops.map { LatLng(it.latitude, it.longitude) } +
        paths.flatten().map { LatLng(it.latitude, it.longitude) }
    return boundsOf(places)
}

/** Null if [places] are not two at least: the library throws an exception for only one. */
internal fun boundsOf(places: List<LatLng>): LatLngBounds? =
    if (places.distinct().size > 1) LatLngBounds.Builder().includes(places).build() else null

/** The [wanted] padding, or less if the map is small. All in pixels. */
internal fun paddingFor(width: Float, height: Float, wanted: Float): Int =
    minOf(wanted, minOf(width, height) / MAX_PADDING_PART).toInt()

/** Shows all of [bounds] the first time. Later, the map stays where the user left it. */
@Composable
internal fun FrameLineOnce(map: MapLibreMap?, bounds: LatLngBounds?) {
    var isFramed by rememberSaveable { mutableStateOf(false) }
    val padding = with(LocalDensity.current) { linePadding.toPx() }
    LaunchedEffect(map, bounds) {
        if (isFramed || map == null || bounds == null) return@LaunchedEffect
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) { map.moveCamera(map.cameraFor(bounds, padding)) }
        isFramed = true
    }
}

/** Shows all of [bounds] again, after the user has moved the map. */
@Composable
internal fun FitLineButton(map: MapLibreMap?, bounds: LatLngBounds, modifier: Modifier = Modifier) {
    val padding = with(LocalDensity.current) { linePadding.toPx() }
    SmallFloatingActionButton(
        onClick = { map?.animateCamera(map.cameraFor(bounds, padding)) },
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Icon(painterResource(R.drawable.map_ic_fit), stringResource(R.string.map_fit_line))
    }
}

internal fun MapLibreMap.cameraFor(bounds: LatLngBounds, padding: Float): CameraUpdate =
    CameraUpdateFactory.newLatLngBounds(bounds, paddingFor(width, height, padding))

@ThemePreviews
@Composable
private fun FitLineButtonPreview() {
    TransporteMadridTheme { FitLineButton(map = null, bounds = LatLngBounds.world()) }
}
