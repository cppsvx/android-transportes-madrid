package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import com.vxmad.transport.core.common.parking.CarParkNow
import com.vxmad.transport.core.common.parking.ParkingLevel
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** The source and the layer of the car parks. */
internal const val CAR_PARKS = "car-parks"
private const val CAR_PARK_COUNTS = "car-park-counts"
private const val ID_PROPERTY = "carParkId"

/** There are few of them, so they can be bigger than the bike stations. */
private const val FAR_RADIUS = 5f
private const val NEAR_RADIUS = 16f
private const val BORDER_WIDTH = 1f

/**
 * A map with the [carParks] of the city. Each one has the colour of its level, and from near also its free
 * spaces, or a "P" if nobody knows them. The rest is as in [BikesMap].
 */
@Composable
fun CarParksMap(
    carParks: List<CarParkNow>,
    colours: Map<ParkingLevel, ModeAccent>,
    onCarParkClick: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    me: MyLocation? = null,
    buttons: @Composable () -> Unit = {},
) {
    val state = rememberMapState(null, colours) { hasBackground -> withCarParks(colours, hasFonts = hasBackground) }
    LaunchedEffect(state.loaded, carParks) {
        val style = state.loaded?.style ?: return@LaunchedEffect
        val features = withContext(Dispatchers.Default) { carParks.toCarParkFeatures() }
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) {
            // Does nothing if another style is taking the place of this one.
            if (style.isFullyLoaded) style.getSourceAs<GeoJsonSource>(CAR_PARKS)?.setGeoJson(features)
        }
    }
    MyLocationLayer(state.map, state.loaded?.style, me)
    MapTaps(state.map) { place, reach ->
        val carPark = nearestFeature(place, reach, CAR_PARKS)
        carPark?.let { onCarParkClick(it.toCarParkId()) }
        carPark != null
    }
    MapFrame(
        state = state,
        descriptionRes = R.string.map_car_parks_description,
        failureRes = R.string.map_car_parks_background_failed,
        modifier = modifier,
        buttons = buttons,
    )
}

/** Without [hasFonts] there are no numbers. */
private fun Style.Builder.withCarParks(colours: Map<ParkingLevel, ModeAccent>, hasFonts: Boolean): Style.Builder {
    withSource(GeoJsonSource(CAR_PARKS))
    carParkLayers(colours, hasFonts).forEach(::withLayer)
    return this
}

/** From the lowest to the highest. */
internal fun carParkLayers(colours: Map<ParkingLevel, ModeAccent>, hasFonts: Boolean): List<Layer> {
    val circles = CircleLayer(CAR_PARKS, CAR_PARKS).withProperties(
        circleColor(byLevel(colours) { it.container.toArgb() }),
        circleStrokeColor(byLevel(colours) { it.content.toArgb() }),
        circleStrokeWidth(BORDER_WIDTH),
        circleRadius(byZoom(far = FAR_RADIUS, near = NEAR_RADIUS)),
    )
    return if (hasFonts) listOf(circles, countLayer(CAR_PARK_COUNTS, CAR_PARKS, colours)) else listOf(circles)
}

internal fun List<CarParkNow>.toCarParkFeatures(): FeatureCollection = FeatureCollection.fromFeatures(
    map { now ->
        val place = now.carPark.place
        Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).apply {
            addStringProperty(ID_PROPERTY, now.carPark.id)
            addLevel(now.level, now.freeSpaces?.count?.toString() ?: "P")
        }
    },
)

internal val Feature.isCarPark get() = hasNonNullValueForProperty(ID_PROPERTY)

internal fun Feature.toCarParkId(): String = getStringProperty(ID_PROPERTY)
