package com.vxmad.transport.core.map

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

/** The background map: streets, names and parks (docs/DECISIONS.md, D4). */
internal const val STYLE_URL = "https://tiles.openfreemap.org/styles/positron"

/** Only a plain colour, for when the background cannot be loaded: the stops do not need it. */
private const val BLANK_STYLE =
    """{"version":8,"sources":{},"layers":[{"id":"background","type":"background",""" +
        """"paint":{"background-color":"#eeeeee"}}]}"""

/** After it, the stops are shown without waiting for the background. */
private val styleTimeout = 10.seconds

internal class LoadedStyle(val style: Style, val hasBackground: Boolean)

/**
 * [addLayers] receives the style before it loads, to add to it what goes over the background. It also
 * receives whether the style has a background, because the plain one has no fonts.
 */
internal suspend fun MapLibreMap.loadStyle(
    mapView: MapView,
    addLayers: Style.Builder.(hasBackground: Boolean) -> Style.Builder,
): LoadedStyle = withContext(Dispatchers.Main.immediate) {
    val style = withTimeoutOrNull(styleTimeout) { load(mapView, Style.Builder().fromUri(STYLE_URL).addLayers(true)) }
    if (style != null) {
        LoadedStyle(style, hasBackground = true)
    } else {
        val blank = load(mapView, Style.Builder().fromJson(BLANK_STYLE).addLayers(false))
        LoadedStyle(checkNotNull(blank) { "Wrong blank style" }, hasBackground = false)
    }
}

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
