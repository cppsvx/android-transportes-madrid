package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.locationProblem
import com.vxmad.transport.transit.kit.location.rememberLocation
import com.vxmad.transport.transit.kit.location.rememberLocationAccess
import com.vxmad.transport.transit.kit.location.solve
import com.vxmad.transport.transit.kit.R as KitR

/** Where the user is, for a journey that starts or ends there. */
internal sealed interface MyPlace {
    /** The journey does not use it. */
    data object NotNeeded : MyPlace

    data object Searching : MyPlace

    data class Found(val place: GeoPoint) : MyPlace

    /** Without a [problem], the user has not been asked. */
    class Unknown(val problem: LocationProblem?, val onRequest: () -> Unit) : MyPlace
}

/** The phone looks for it only while it [isNeeded] and the screen is visible. */
@Composable
internal fun rememberMyPlace(isNeeded: Boolean): MyPlace {
    val access = rememberLocationAccess()
    val location = rememberLocation(access.permission, isNeeded)
    val problem = locationProblem(access, location)
    return when {
        !isNeeded -> MyPlace.NotNeeded
        location is LocationState.Found -> MyPlace.Found(location.location.place)
        problem != null || !access.permission.isGranted -> MyPlace.Unknown(problem, access.request)
        else -> MyPlace.Searching
    }
}

/** Shown instead of the journeys while they cannot be looked for. */
@Composable
internal fun WaitForMyPlace(place: MyPlace) {
    val context = LocalContext.current
    Column {
        when (place) {
            MyPlace.Searching -> {
                LoadingState()
                EmptyState(message = stringResource(KitR.string.kit_location_searching))
            }

            is MyPlace.Unknown -> if (place.problem != null) {
                WarningBanner(
                    message = stringResource(place.problem.messageRes),
                    modifier = Modifier.padding(Spacing.medium),
                ) {
                    BannerButton(
                        text = stringResource(place.problem.solutionRes),
                        onClick = { context.solve(place.problem) },
                    )
                }
            } else {
                Button(onClick = place.onRequest, modifier = Modifier.padding(Spacing.medium)) {
                    Text(stringResource(KitR.string.kit_nearby_use_location))
                }
            }

            MyPlace.NotNeeded, is MyPlace.Found -> Unit
        }
    }
}
