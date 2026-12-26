package com.vxmad.transport.transit.kit.nearby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.data.location.LocationState
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.R
import com.vxmad.transport.transit.kit.location.LocationAccess
import com.vxmad.transport.transit.kit.location.LocationPermission
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.locationProblem

/** From where the distances are measured, or why it is not known. */
internal sealed interface NearbyOrigin {
    /** A place of the map. */
    data object Chosen : NearbyOrigin

    data class User(val isApproximate: Boolean) : NearbyOrigin

    data object Searching : NearbyOrigin

    data object NotAsked : NearbyOrigin

    data class Unknown(val problem: LocationProblem) : NearbyOrigin
}

internal class NearbyActions(
    val onBack: () -> Unit,
    val onOpenStop: (StopRef) -> Unit,
    val onChooseOnMap: () -> Unit,
    val onUseLocation: () -> Unit,
    val onSolve: (LocationProblem) -> Unit,
    val onDownload: () -> Unit,
)

internal fun userOrigin(access: LocationAccess, location: LocationState?, state: NearbyUiState): NearbyOrigin {
    val problem = locationProblem(access, location)
    return when {
        problem != null -> NearbyOrigin.Unknown(problem)

        !access.permission.isGranted -> NearbyOrigin.NotAsked

        // Coming back from a stop, the previous list stays until the location is known again.
        location is LocationState.Found || state is NearbyUiState.Found ->
            NearbyOrigin.User(isApproximate = access.permission == LocationPermission.APPROXIMATE)

        else -> NearbyOrigin.Searching
    }
}

@Composable
internal fun AskForLocation(actions: NearbyActions) {
    OriginColumn {
        EmptyState(message = stringResource(R.string.kit_nearby_ask))
        Button(onClick = actions.onUseLocation) { Text(stringResource(R.string.kit_nearby_use_location)) }
        ChooseOnMapButton(actions)
    }
}

@Composable
internal fun SearchingLocation(actions: NearbyActions) {
    OriginColumn {
        LoadingState()
        EmptyState(message = stringResource(R.string.kit_location_searching))
        // Indoors it can take very long.
        ChooseOnMapButton(actions)
    }
}

@Composable
internal fun NoLocation(problem: LocationProblem, actions: NearbyActions) {
    OriginColumn {
        EmptyState(message = stringResource(problem.messageRes))
        Button(onClick = { actions.onSolve(problem) }) { Text(stringResource(problem.solutionRes)) }
        ChooseOnMapButton(actions)
    }
}

@Composable
internal fun ChooseOnMapButton(actions: NearbyActions) {
    TextButton(onClick = actions.onChooseOnMap, modifier = Modifier.padding(horizontal = Spacing.small)) {
        Text(stringResource(R.string.kit_nearby_choose))
    }
}

@Composable
internal fun ApproximateLocation(actions: NearbyActions) {
    WarningBanner(
        message = stringResource(R.string.kit_nearby_approximate),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    ) {
        // The settings and not another request, which Android ignores after two refusals.
        BannerButton(
            text = stringResource(R.string.kit_nearby_precise),
            onClick = { actions.onSolve(LocationProblem.DENIED) },
        )
    }
}

@Composable
internal fun StraightLineNote() {
    Text(
        text = stringResource(R.string.kit_nearby_straight_line),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun OriginColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}
