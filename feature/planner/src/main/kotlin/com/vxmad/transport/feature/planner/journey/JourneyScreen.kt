package com.vxmad.transport.feature.planner.journey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.RealTimeState
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.LiveItinerary
import com.vxmad.transport.core.common.planner.RideUpdate
import com.vxmad.transport.core.common.planner.withUpdates
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.feature.planner.JourneysUiState
import com.vxmad.transport.feature.planner.Notes
import com.vxmad.transport.feature.planner.PlannerViewModel
import com.vxmad.transport.feature.planner.R
import com.vxmad.transport.feature.planner.durationText
import com.vxmad.transport.feature.planner.isWorthShowing
import com.vxmad.transport.feature.planner.previewItineraries
import com.vxmad.transport.feature.planner.previewTime
import com.vxmad.transport.transit.kit.DataAttribution
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.departures.RealTimeText
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Duration.Companion.minutes
import com.vxmad.transport.transit.kit.R as KitR

/**
 * The journey of [planner] in the position [index], leg by leg, with the real time that there is.
 * [onShowOnMap] receives the position of a leg.
 */
@Composable
fun JourneyScreen(
    index: Int,
    navigation: JourneyNavigation,
    onShowOnMap: (leg: Int) -> Unit,
    planner: PlannerViewModel,
    modifier: Modifier = Modifier,
) {
    val itinerary = rememberJourney(planner, index, navigation.onMissing) ?: return
    val viewModel = koinViewModel<JourneyViewModel> { parametersOf(itinerary) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by planner.form.collectAsStateWithLifecycle()
    JourneyContent(
        state = state,
        isStepFree = form.isStepFree,
        navigation = navigation,
        onShowOnMap = onShowOnMap,
        // Then this journey is missing, which returns to the list.
        onSearchAgain = planner::forgetJourneys,
        modifier = modifier,
    )
}

/** Null, and it calls [onMissing], if there are no journeys. That happens after the death of the process. */
@Composable
internal fun rememberJourney(planner: PlannerViewModel, index: Int, onMissing: () -> Unit): Itinerary? {
    val journeys by planner.journeys.collectAsStateWithLifecycle()
    val itinerary = (journeys as? JourneysUiState.Found)?.itineraries?.getOrNull(index)
    LaunchedEffect(itinerary == null) { if (itinerary == null) onMissing() }
    return itinerary
}

@Composable
internal fun JourneyContent(
    state: JourneyUiState,
    isStepFree: Boolean,
    navigation: JourneyNavigation,
    onShowOnMap: (leg: Int) -> Unit,
    onSearchAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val journey = state.journey
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.planner_journey), onBack = navigation.onBack)
        LazyColumn(modifier = Modifier.weight(1f)) {
            item { JourneySummary(state) }
            if (journey.problem != null) item { ProblemBanner(onSearchAgain) }
            itemsIndexed(journey.legs) { index, leg ->
                when (val expected = leg.expected) {
                    is ItineraryLeg.Walk -> if (expected.isWorthShowing) WalkRow(expected)

                    is ItineraryLeg.Ride -> RideRows(
                        leg = leg,
                        onOpenStop = navigation.onOpenStop,
                        onShowOnMap = { onShowOnMap(index) },
                    )
                }
            }
            item { Notes(listOf(journey.planned), isStepFree) }
            if (journey.planned.modes.isNotEmpty()) item { DataAttribution(journey.planned.modes) }
        }
    }
}

/** When to leave, the times of the whole journey, and if they are real. */
@Composable
private fun JourneySummary(state: JourneyUiState) {
    val planned = state.journey.planned
    val expected = state.journey.expected
    Column(
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        // With a problem, the times of the end are no longer true.
        if (state.journey.problem == null) {
            val hint = leaveHint(expected.start, expected.end, state.now)
            Text(
                text = leaveText(hint, expected.start),
                modifier = Modifier.semantics { if (hint.isMilestone) liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.headlineSmall,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                val style = MaterialTheme.typography.titleLarge
                ExpectedTime(planned.start, expected.start, style = style)
                Text(text = "–", style = style)
                ExpectedTime(planned.end, expected.end, style = style)
                Text(text = durationText(expected.start, expected.end), style = style)
            }
        }
        if (state.journey.realTime == RealTimeState.UNAVAILABLE) {
            WarningBanner(message = stringResource(KitR.string.kit_live_unavailable))
        }
        // A journey only with Metro says that its times are approximate.
        if (planned.rides.any { !it.isEstimated }) RealTimeText(state.journey.realTime, state.journey.updatedAt)
    }
}

@Composable
private fun ProblemBanner(onSearchAgain: () -> Unit) {
    WarningBanner(
        message = stringResource(R.string.planner_problem),
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
    ) {
        BannerButton(text = stringResource(R.string.planner_again), onClick = onSearchAgain)
    }
}

/** For previews and tests: from Sol to Barajas, and what the real time says of its train. */
internal fun previewJourney(update: RideUpdate? = null, realTime: RealTimeState = RealTimeState.LIVE): JourneyUiState {
    val itinerary = previewItineraries().first()
    val updates = update?.let { mapOf(1 to it) }.orEmpty()
    return JourneyUiState(LiveItinerary(itinerary.withUpdates(updates), realTime, updatedAt = previewTime), previewTime)
}

@ThemePreviews
@Composable
private fun LateJourneyPreview() = JourneyPreview(previewJourney(RideUpdate(mapOf(0 to 4.minutes))))

@ThemePreviews
@Composable
private fun CancelledJourneyPreview() = JourneyPreview(previewJourney(RideUpdate(emptyMap(), isCancelled = true)))

@ThemePreviews
@Composable
private fun JourneyWithoutRealTimePreview() = JourneyPreview(previewJourney(realTime = RealTimeState.UNAVAILABLE))

@Composable
private fun JourneyPreview(state: JourneyUiState) {
    TransporteMadridTheme {
        Surface { JourneyContent(state, isStepFree = false, JourneyNavigation({}, {}, {}), {}, onSearchAgain = {}) }
    }
}
