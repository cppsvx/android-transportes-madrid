package com.vxmad.transport.core.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import com.vxmad.transport.core.common.bikes.BikeLevel
import com.vxmad.transport.core.common.bikes.BikeStationRef
import com.vxmad.transport.core.common.bikes.BikeSystem
import com.vxmad.transport.core.common.bikes.GenericBikeStation
import com.vxmad.transport.core.common.parking.CarParkNow
import com.vxmad.transport.core.common.parking.ParkingLevel
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection

/** What can be over the stops of a [StopsMap]. There can be only one of each class. */
sealed class MapMarks {
    /** The name of their source and of the layer that can be tapped. */
    internal abstract val source: String

    /** If it changes, the layers are made again. */
    internal abstract val look: Any

    /** What is drawn. */
    internal abstract val places: List<Any>

    /** From the lowest to the highest. */
    internal abstract fun layers(hasFonts: Boolean): List<Layer>

    internal abstract fun features(): FeatureCollection
}

/** The [stations], as in [BikesMap]. */
class BikeMarks(
    val stations: List<GenericBikeStation>,
    private val colours: Map<BikeLevel, ModeAccent>,
    private val rings: Map<BikeSystem, Color>,
    val onClick: (BikeStationRef) -> Unit,
) : MapMarks() {
    override val source get() = BIKES
    override val look get() = colours to rings
    override val places get() = stations
    override fun layers(hasFonts: Boolean) = bikeLayers(colours, rings, hasFonts)
    override fun features() = stations.toBikeFeatures()
}

/** The [carParks], as in [CarParksMap]. */
class CarParkMarks(
    val carParks: List<CarParkNow>,
    private val colours: Map<ParkingLevel, ModeAccent>,
    val onClick: (id: String) -> Unit,
) : MapMarks() {
    override val source get() = CAR_PARKS
    override val look get() = colours
    override val places get() = carParks
    override fun layers(hasFonts: Boolean) = carParkLayers(colours, hasFonts)
    override fun features() = carParks.toCarParkFeatures()
}

/**
 * Draws the [marks] over the stops and under the user. They are added to the style that is already [loaded], so
 * that the background does not load again when one comes or goes.
 */
@Composable
internal fun MarksLayers(loaded: LoadedStyle?, marks: List<MapMarks>) {
    marks.forEach { key(it.source) { MarksLayer(loaded, it) } }
}

@Composable
private fun MarksLayer(loaded: LoadedStyle?, marks: MapMarks) {
    val look = marks.look
    DisposableEffect(loaded, look) {
        val added = loaded?.add(marks).orEmpty()
        onDispose { loaded?.style?.remove(added, marks.source) }
    }
    LaunchedEffect(loaded, look, marks.places) {
        val style = loaded?.style ?: return@LaunchedEffect
        val features = withContext(Dispatchers.Default) { marks.features() }
        // The map library only works on the main thread, and the effects of a Compose test do not run there.
        withContext(Dispatchers.Main.immediate) {
            // Does nothing if another style is taking the place of this one.
            if (style.isFullyLoaded) style.getSourceAs<GeoJsonSource>(marks.source)?.setGeoJson(features)
        }
    }
}

/** Returns the names of the layers that it adds. */
private fun LoadedStyle.add(marks: MapMarks): List<String> {
    if (!style.isFullyLoaded) return emptyList()
    style.addSource(GeoJsonSource(marks.source))
    val layers = marks.layers(hasFonts = hasBackground)
    // Each one goes right over the stops, so the last one that is added is the lowest.
    layers.asReversed().forEach { style.addLayerAbove(it, FOCUS) }
    return layers.map { it.id }
}

/** A style that was replaced, or whose map is closed, has nothing to remove. */
private fun Style.remove(layers: List<String>, source: String) {
    if (!isFullyLoaded) return
    layers.forEach(::removeLayer)
    removeSource(source)
}
