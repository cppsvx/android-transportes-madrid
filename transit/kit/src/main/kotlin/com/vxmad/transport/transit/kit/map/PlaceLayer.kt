package com.vxmad.transport.transit.kit.map

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.vxmad.transport.core.common.GeoArea
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.map.MapMarks

/** The region of Madrid. Outside it there is nothing to show in any [PlaceLayer]. */
private val region = GeoArea(south = 39.88, west = -4.58, north = 41.17, east = -3.05)

/**
 * A layer of the map with places that are not stops, such as the bike stations. The feature that knows them
 * makes it, because this module cannot see the features. The choice of the user is saved with its [id].
 *
 * [load] gives what there is now, and receives where the user is, if it is known. It is only called while the
 * layer is on, so what it collects uses the network only then.
 */
class PlaceLayer(
    val id: String,
    @param:StringRes val nameRes: Int,
    @param:DrawableRes val iconRes: Int,
    val accent: @Composable () -> ModeAccent,
    val load: @Composable (user: GeoPoint?) -> PlaceLayerState,
)

/**
 * [marks] is null while there is nothing to draw. [notice] goes over the map, for example to say that there is
 * no connection, and [sheet] is that of the place that the user opened.
 */
class PlaceLayerState(
    val marks: MapMarks?,
    val notice: @Composable () -> Unit = {},
    val sheet: @Composable () -> Unit = {},
)

/** The layers of places that are [offered] here, and the ids of those that are [on], also if they are not offered. */
internal class PlacesChoice(
    val offered: List<PlaceLayer> = emptyList(),
    val on: Set<String> = emptySet(),
    val onChange: (Set<String>) -> Unit = {},
) {
    /** Away from Madrid, a layer that is on waits: its notices would be about places that are not on the map. */
    val shown: List<PlaceLayer> get() = offered.filter { it.id in on }

    /** What the layers that are [shown] have now. The others are not loaded. */
    @Composable
    fun load(user: GeoPoint?): List<PlaceLayerState> = shown.map { key(it.id) { it.load(user) } }
}

/** [area] is what the map shows, or null if it is not known yet. */
internal fun List<PlaceLayer>.offeredIn(area: GeoArea?): List<PlaceLayer> =
    if (area == null || area.overlaps(region)) this else emptyList()

private val placesSaver: Saver<Set<String>, Any> = Saver(
    save = { ArrayList(it) },
    restore = { ids -> (ids as List<*>).map { it as String }.toSet() },
)

/** The ids of the layers of places that are on: none at first. */
@Composable
internal fun rememberPlacesOn(): MutableState<Set<String>> =
    rememberSaveable(stateSaver = placesSaver) { mutableStateOf(emptySet()) }
