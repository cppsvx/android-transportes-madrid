package com.vxmad.transport.transit.kit.location

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R

/** Why the app cannot know where the user is, and the button to solve it in the settings of the phone. */
internal enum class LocationProblem(@param:StringRes val messageRes: Int, @param:StringRes val solutionRes: Int) {
    DENIED(R.string.kit_location_denied, R.string.kit_location_open_settings),
    DISABLED(R.string.kit_location_disabled, R.string.kit_location_turn_on),
}

/** Null if there is none, or it is not known yet. */
internal fun locationProblem(access: LocationAccess, location: LocationState?): LocationProblem? = when {
    access.permission.isGranted -> LocationProblem.DISABLED.takeIf { location == LocationState.Disabled }
    access.wasDenied -> LocationProblem.DENIED
    else -> null
}

/** Opens the settings where the user can solve it. Android does not let ask again after two refusals. */
internal fun Context.solve(problem: LocationProblem) {
    val settings = when (problem) {
        LocationProblem.DENIED ->
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

        LocationProblem.DISABLED -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    }
    try {
        startActivity(settings)
    } catch (_: ActivityNotFoundException) {
        // Some phones do not have that screen.
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

/** Over a map, which the user can still move by hand. */
@Composable
internal fun LocationProblemBanner(problem: LocationProblem, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    WarningBanner(
        message = stringResource(problem.messageRes) + " " + stringResource(R.string.kit_location_move_map),
        modifier = modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    ) {
        BannerButton(text = stringResource(problem.solutionRes), onClick = { context.solve(problem) })
        BannerButton(text = stringResource(R.string.kit_location_go_on), onClick = onDismiss)
    }
}

@ThemePreviews
@Composable
private fun LocationProblemPreview() {
    TransporteMadridTheme {
        Surface { Column { LocationProblem.entries.forEach { LocationProblemBanner(it, onDismiss = {}) } } }
    }
}
