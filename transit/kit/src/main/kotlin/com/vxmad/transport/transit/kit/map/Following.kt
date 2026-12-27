package com.vxmad.transport.transit.kit.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.vxmad.transport.core.common.UserLocation
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.map.MyLocation
import com.vxmad.transport.transit.kit.location.LocationAccess
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.LocationProblemBanner
import com.vxmad.transport.transit.kit.location.locationProblem
import com.vxmad.transport.transit.kit.location.rememberLocation
import com.vxmad.transport.transit.kit.location.rememberLocationAccess

/** Where the user is, and whether they want that the map follows them. */
class Following internal constructor(
    val access: LocationAccess,
    private val state: LocationState?,
    private val isOn: Boolean,
    private val onChange: (Boolean) -> Unit,
) {
    /** Null while it is not known. */
    val location: UserLocation? get() = (state as? LocationState.Found)?.location

    /** Null if there is none. */
    val problem: LocationProblem? get() = locationProblem(access, state)

    /** For the map. */
    val me get() = MyLocation(location, isFollowed = isOn, onLeave = { onChange(false) })

    /** For when the map has to go to another place. */
    fun stop() = onChange(false)

    @Composable
    fun Button() = FollowButton(
        isFollowing = isOn && location != null,
        isSearching = isOn && state == LocationState.Searching,
        onClick = {
            onChange(true)
            if (!access.permission.isGranted) access.request()
        },
    )

    /** Why the map cannot follow the user. Nothing if they did not ask for it. */
    @Composable
    fun Notice() {
        problem?.takeIf { isOn }?.let { LocationProblemBanner(it, onDismiss = { onChange(false) }) }
    }
}

/** The location is used only if the user already gave permission. */
@Composable
fun rememberFollowing(): Following {
    val access = rememberLocationAccess()
    var isOn by rememberSaveable { mutableStateOf(false) }
    val location = rememberLocation(access.permission, isNeeded = true)
    return Following(access, location, isOn, onChange = { isOn = it })
}
