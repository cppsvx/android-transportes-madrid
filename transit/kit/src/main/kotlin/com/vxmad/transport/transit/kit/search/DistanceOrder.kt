package com.vxmad.transport.transit.kit.search

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.location.LocationAccess
import com.vxmad.transport.transit.kit.location.LocationPermission
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.locationProblem

/** Whether the results go from near to far. The search works without it. */
internal sealed interface DistanceOrder {
    data class Nearest(val isApproximate: Boolean) : DistanceOrder

    data object Searching : DistanceOrder

    /** The user can ask for it. */
    data object Offered : DistanceOrder

    data class Failed(val problem: LocationProblem) : DistanceOrder
}

internal class DistanceActions(val onAsk: () -> Unit, val onSolve: (LocationProblem) -> Unit, val onGiveUp: () -> Unit)

internal class Distance(val order: DistanceOrder, val actions: DistanceActions)

/** The results on the screen were measured from [near]. A problem matters only if the user [hasAsked]. */
internal fun distanceOrder(
    access: LocationAccess,
    location: LocationState?,
    hasAsked: Boolean,
    near: GeoPoint?,
): DistanceOrder {
    val problem = locationProblem(access, location)
    return when {
        problem != null && hasAsked -> DistanceOrder.Failed(problem)
        problem != null || !access.permission.isGranted -> DistanceOrder.Offered
        near == null -> DistanceOrder.Searching
        else -> DistanceOrder.Nearest(isApproximate = access.permission == LocationPermission.APPROXIMATE)
    }
}

@Composable
internal fun DistanceHeader(order: DistanceOrder, actions: DistanceActions) = when (order) {
    is DistanceOrder.Nearest ->
        Note(if (order.isApproximate) R.string.kit_nearby_approximate else R.string.kit_nearby_straight_line)

    DistanceOrder.Searching -> Note(R.string.kit_location_searching)

    DistanceOrder.Offered ->
        TextButton(onClick = actions.onAsk, modifier = Modifier.padding(horizontal = Spacing.small)) {
            Text(stringResource(R.string.kit_search_by_distance))
        }

    is DistanceOrder.Failed ->
        WarningBanner(
            message = stringResource(order.problem.messageRes),
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        ) {
            BannerButton(
                text = stringResource(order.problem.solutionRes),
                onClick = { actions.onSolve(order.problem) },
            )
            BannerButton(text = stringResource(R.string.kit_location_go_on), onClick = actions.onGiveUp)
        }
}

@Composable
private fun Note(textRes: Int) {
    Text(
        text = stringResource(textRes),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
