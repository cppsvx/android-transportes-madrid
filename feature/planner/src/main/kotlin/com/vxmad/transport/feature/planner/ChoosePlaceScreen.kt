package com.vxmad.transport.feature.planner

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.ModeBadge
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.location.LocationProblem
import com.vxmad.transport.transit.kit.location.rememberLocationAccess
import com.vxmad.transport.transit.kit.location.solve
import com.vxmad.transport.transit.kit.previewStop
import com.vxmad.transport.transit.kit.R as KitR

/** The ways to choose where a journey starts or ends. It calls [onChosen] after the ones that finish here. */
@Composable
fun ChoosePlaceScreen(
    end: JourneyEnd,
    onBack: () -> Unit,
    onSearchStop: () -> Unit,
    onChooseOnMap: () -> Unit,
    onChosen: () -> Unit,
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    val access = rememberLocationAccess()
    // The answer to the permission arrives later, and maybe to another copy of the screen.
    var wantsLocation by rememberSaveable { mutableStateOf(false) }
    val canUseLocation = wantsLocation && access.permission.isGranted
    LaunchedEffect(canUseLocation) {
        if (canUseLocation) {
            wantsLocation = false
            viewModel.choose(end, PlaceChoice.MyLocation)
            onChosen()
        }
    }

    ChoosePlaceContent(
        end = end,
        favourites = favourites,
        isLocationDenied = access.wasDenied,
        actions = ChoosePlaceActions(
            onBack = onBack,
            onUseLocation = {
                wantsLocation = true
                if (!access.permission.isGranted) access.request()
            },
            onSolveLocation = { context.solve(LocationProblem.DENIED) },
            onSearchStop = onSearchStop,
            onChooseOnMap = onChooseOnMap,
            onChooseStop = {
                viewModel.choose(end, PlaceChoice.AtStop(it))
                onChosen()
            },
        ),
        modifier = modifier,
    )
}

internal class ChoosePlaceActions(
    val onBack: () -> Unit,
    val onUseLocation: () -> Unit,
    val onSolveLocation: () -> Unit,
    val onSearchStop: () -> Unit,
    val onChooseOnMap: () -> Unit,
    val onChooseStop: (Stop) -> Unit,
)

@Composable
internal fun ChoosePlaceContent(
    end: JourneyEnd,
    favourites: List<Stop>,
    isLocationDenied: Boolean,
    actions: ChoosePlaceActions,
    modifier: Modifier = Modifier,
) {
    val titleRes = when (end) {
        JourneyEnd.ORIGIN -> R.string.planner_choose_origin
        JourneyEnd.DESTINATION -> R.string.planner_choose_destination
    }
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(titleRes), onBack = actions.onBack)
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (isLocationDenied) item { LocationDenied(actions.onSolveLocation) }
            item {
                WayRow(stringResource(R.string.planner_search_stop), KitR.drawable.kit_ic_search, actions.onSearchStop)
            }
            item {
                val text = stringResource(R.string.planner_my_location)
                WayRow(text, KitR.drawable.kit_ic_my_location, actions.onUseLocation)
            }
            item {
                val text = stringResource(KitR.string.kit_nearby_choose)
                WayRow(text, KitR.drawable.kit_ic_place, actions.onChooseOnMap)
            }
            if (favourites.isNotEmpty()) {
                item { SectionHeader(stringResource(KitR.string.kit_favourite_stops)) }
                items(favourites, key = { "${it.mode.name}/${it.id}" }) { stop ->
                    ListCell(
                        title = stop.name,
                        leading = { ModeBadge(stop.mode) },
                        onClick = { actions.onChooseStop(stop) },
                    )
                }
                item { DataAttribution(favourites.map { it.mode }) }
            }
        }
    }
}

@Composable
private fun WayRow(text: String, @DrawableRes iconRes: Int, onClick: () -> Unit) {
    ListCell(
        title = text,
        leading = { Icon(painterResource(iconRes), contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun LocationDenied(onSolve: () -> Unit) {
    WarningBanner(
        message = stringResource(LocationProblem.DENIED.messageRes),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    ) {
        BannerButton(text = stringResource(LocationProblem.DENIED.solutionRes), onClick = onSolve)
    }
}

@ThemePreviews
@Composable
private fun ChoosePlacePreview() {
    TransporteMadridTheme {
        Surface {
            ChoosePlaceContent(
                end = JourneyEnd.ORIGIN,
                favourites = listOf(previewStop(TransportMode.METRO, "Sol")),
                isLocationDenied = true,
                actions = ChoosePlaceActions({}, {}, {}, {}, {}, {}),
            )
        }
    }
}
