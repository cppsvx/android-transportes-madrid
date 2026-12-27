package com.vxmad.transport.transit.kit.location

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing

/** What a list that goes from near to far knows about the user: where they are, or why it is not known. */
data class ListOrigin(
    val place: GeoPoint? = null,
    val problem: LocationProblem? = null,
    /** Whether the app has to ask for the permission. */
    val canAsk: Boolean = false,
)

/** The way to have the nearest things of a list first, if they are not. [askText] is that of its button. */
@Composable
fun NearestFirst(askText: String, origin: ListOrigin, onAsk: () -> Unit, onSolve: (LocationProblem) -> Unit) {
    val problem = origin.problem
    when {
        origin.place != null -> Unit

        problem != null -> WarningBanner(
            message = stringResource(problem.messageRes),
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        ) {
            BannerButton(stringResource(problem.solutionRes), onClick = { onSolve(problem) })
        }

        origin.canAsk -> TextButton(onAsk, Modifier.padding(horizontal = Spacing.small)) { Text(askText) }
    }
}
