package com.vxmad.transport.transit.kit.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.data.location.LocationRepository
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R
import kotlinx.coroutines.flow.flowOf
import org.koin.compose.koinInject

/** What the user lets the app know. From Android 12 on, they can give only the area. */
internal enum class LocationPermission {
    NONE,
    APPROXIMATE,
    PRECISE,
    ;

    val isGranted get() = this != NONE
}

/** [wasDenied] is whether the user has just said no. [request] asks for the permission, and explains why if needed. */
internal class LocationAccess(val permission: LocationPermission, val wasDenied: Boolean, val request: () -> Unit)

/** Nothing is asked for until [LocationAccess.request]. */
@Composable
internal fun rememberLocationAccess(): LocationAccess {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var permission by remember { mutableStateOf(context.locationPermission()) }
    var wasDenied by rememberSaveable { mutableStateOf(false) }
    var isExplaining by rememberSaveable { mutableStateOf(false) }

    // Not what the result says: it has only what was asked for now.
    fun update() {
        permission = context.locationPermission()
        if (permission.isGranted) wasDenied = false
    }
    val launcher = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        update()
        wasDenied = !permission.isGranted
    }
    // The user can also change it in the settings of the phone.
    LifecycleResumeEffect(Unit) {
        update()
        onPauseOrDispose {}
    }

    // Android asks for both together, and lets the user choose.
    fun ask() = launcher.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
    if (isExplaining) {
        LocationExplanation(
            onAccept = {
                isExplaining = false
                ask()
            },
            onDismiss = {
                isExplaining = false
                wasDenied = true
            },
        )
    }
    return LocationAccess(permission, wasDenied) {
        val hasSaidNo =
            activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, ACCESS_COARSE_LOCATION)
        if (hasSaidNo) isExplaining = true else ask()
    }
}

/** Null if it is not [isNeeded] or there is no permission. The phone looks for it only while the screen is visible. */
@Composable
internal fun rememberLocation(
    permission: LocationPermission,
    isNeeded: Boolean,
    repository: LocationRepository = koinInject(),
): LocationState? {
    // A new permission needs a new search, which can be more precise.
    val states = remember(repository, permission, isNeeded) {
        if (isNeeded && permission.isGranted) repository.states() else flowOf(null)
    }
    val state by states.collectAsStateWithLifecycle(initialValue = null)
    return state.takeIf { isNeeded && permission.isGranted }
}

private fun Context.locationPermission(): LocationPermission {
    fun isGranted(name: String) = ContextCompat.checkSelfPermission(this, name) == PERMISSION_GRANTED
    return when {
        isGranted(ACCESS_FINE_LOCATION) -> LocationPermission.PRECISE
        isGranted(ACCESS_COARSE_LOCATION) -> LocationPermission.APPROXIMATE
        else -> LocationPermission.NONE
    }
}

/** For who has already said no once: Android asks to explain it before asking again. */
@Composable
private fun LocationExplanation(onAccept: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onAccept) { Text(stringResource(R.string.kit_location_continue)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.kit_location_not_now)) }
        },
        title = { Text(stringResource(R.string.kit_location_why_title)) },
        text = { Text(stringResource(R.string.kit_location_why)) },
    )
}

@ThemePreviews
@Composable
private fun LocationExplanationPreview() {
    TransporteMadridTheme { LocationExplanation(onAccept = {}, onDismiss = {}) }
}
