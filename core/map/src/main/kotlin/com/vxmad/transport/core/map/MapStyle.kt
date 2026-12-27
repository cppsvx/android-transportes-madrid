package com.vxmad.transport.core.map

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.SymbolLayer
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

/**
 * The background map: streets, names and parks (docs/DECISIONS.md, D4). [colour] is that of the ground,
 * which is also seen while the background loads. [textColour] replaces that of its names, if they cannot
 * be read well.
 */
internal enum class MapBackground(val url: String, val colour: String, val textColour: String? = null) {
    LIGHT("https://tiles.openfreemap.org/styles/positron", "#f2f3f0"),
    DARK("https://tiles.openfreemap.org/styles/dark", "#0c0c0c", textColour = "#a0a0a0"),
    ;

    /** Only a plain colour, for when the background cannot be loaded: the stops do not need it. */
    val blankStyle: String
        get() = """{"version":8,"sources":{},"layers":[{"id":"background","type":"background",""" +
            """"paint":{"background-color":"$colour"}}]}"""
}

/** After it, the stops are shown without waiting for the background. */
private val styleTimeout = 10.seconds

internal class LoadedStyle(val style: Style, val hasBackground: Boolean)

/**
 * [addLayers] receives the style before it loads, to add to it what goes over the background. It also
 * receives whether the style has a background, because the plain one has no fonts.
 */
internal suspend fun MapLibreMap.loadStyle(
    mapView: MapView,
    background: MapBackground,
    addLayers: Style.Builder.(hasBackground: Boolean) -> Style.Builder,
): LoadedStyle = withContext(Dispatchers.Main.immediate) {
    val complete = Style.Builder().fromUri(background.url).addLayers(true)
    val style = withTimeoutOrNull(styleTimeout) { load(mapView, complete) }
    if (style != null) {
        background.textColour?.let(style::paintNames)
        LoadedStyle(style, hasBackground = true)
    } else {
        val blank = load(mapView, Style.Builder().fromJson(background.blankStyle).addLayers(false))
        LoadedStyle(checkNotNull(blank) { "Wrong blank style" }, hasBackground = false)
    }
}

/** Changes the colour of the names of the background, but not that of the numbers of the stops and the bikes. */
private fun Style.paintNames(colour: String) = layers
    .filterIsInstance<SymbolLayer>()
    .filter { it.sourceId != STOPS && it.sourceId != BIKES }
    .forEach { it.setProperties(textColor(colour)) }

/** Null if it fails. */
private suspend fun MapLibreMap.load(mapView: MapView, builder: Style.Builder): Style? =
    suspendCancellableCoroutine { continuation ->
        val failure = object : MapView.OnDidFailLoadingMapListener {
            override fun onDidFailLoadingMap(errorMessage: String?) {
                mapView.removeOnDidFailLoadingMapListener(this)
                if (continuation.isActive) continuation.resume(null)
            }
        }
        mapView.addOnDidFailLoadingMapListener(failure)
        continuation.invokeOnCancellation { mapView.removeOnDidFailLoadingMapListener(failure) }
        setStyle(builder) { style ->
            mapView.removeOnDidFailLoadingMapListener(failure)
            if (continuation.isActive) continuation.resume(style)
        }
    }
