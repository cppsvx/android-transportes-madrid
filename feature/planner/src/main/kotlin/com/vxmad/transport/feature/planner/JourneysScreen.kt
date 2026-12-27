package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.FeedStatus
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.refresh.RefreshState
import com.vxmad.transport.core.designsystem.component.BannerButton
import com.vxmad.transport.core.designsystem.component.EmptyState
import com.vxmad.transport.core.designsystem.component.LoadingState
import com.vxmad.transport.core.designsystem.component.WarningBanner
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.NoStops
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.R as KitR

/** The journeys that the form of [viewModel] asks for. [onOpen] receives the position of one of them. */
@Composable
fun JourneysScreen(
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier,
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val state by viewModel.journeys.collectAsStateWithLifecycle()
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val download by viewModel.downloadState.collectAsStateWithLifecycle()

    val isPending = state == JourneysUiState.NotPlanned
    val myPlace = rememberMyPlace(isNeeded = isPending && form.usesMyLocation)
    val canPlan = isPending && (myPlace is MyPlace.Found || myPlace == MyPlace.NotNeeded)
    LaunchedEffect(canPlan) {
        if (canPlan) viewModel.plan((myPlace as? MyPlace.Found)?.place)
    }

    JourneysContent(
        form = form,
        state = state,
        myPlace = myPlace,
        data = DataUiState(statuses, download),
        actions = JourneysActions(
            onBack = onBack,
            onOpen = onOpen,
            onSearchAgain = viewModel::forgetJourneys,
            onDownload = viewModel::download,
        ),
        modifier = modifier,
    )
}

internal class JourneysActions(
    val onBack: () -> Unit,
    val onOpen: (Int) -> Unit,
    val onSearchAgain: () -> Unit,
    val onDownload: () -> Unit,
)

/** The state of the data that the journeys come from. */
internal class DataUiState(statuses: List<FeedStatus>, val download: RefreshState) {
    /** The journeys do not use them. */
    val missing: List<TransportMode> = statuses.filter { it.updatedAt == null }.map { it.mode }
    val isStale: Boolean = statuses.any { it.updatedAt != null && it.isStale }
}

@Composable
internal fun JourneysContent(
    form: PlannerForm,
    state: JourneysUiState,
    myPlace: MyPlace,
    data: DataUiState,
    actions: JourneysActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.planner_journeys), onBack = actions.onBack) {
            if (state is JourneysUiState.Found) {
                IconButton(onClick = actions.onSearchAgain) {
                    Icon(painterResource(KitR.drawable.kit_ic_refresh), stringResource(R.string.planner_again))
                }
            }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            item { FormSummary(form) }
            when (state) {
                JourneysUiState.NotPlanned -> item { WaitForMyPlace(myPlace) }

                JourneysUiState.Searching -> item {
                    LoadingState()
                    EmptyState(message = stringResource(R.string.planner_searching))
                }

                JourneysUiState.NoTimetables -> item { NoStops(data.download, actions.onDownload) }

                is JourneysUiState.Found -> {
                    item { DataWarnings(data, actions.onDownload) }
                    journeys(state.itineraries, form.isStepFree, actions.onOpen)
                }
            }
        }
    }
}

/** The ends of the journey, when it is, and what the user prefers. */
@Composable
private fun FormSummary(form: PlannerForm) {
    val origin = form.origin?.let { placeName(it) }.orEmpty()
    val destination = form.destination?.let { placeName(it) }.orEmpty()
    val spokenEnds = stringResource(R.string.planner_ends_spoken, origin, destination)
    val choices = listOfNotNull(
        timeText(form),
        stringResource(form.preference.labelRes),
        if (form.isStepFree) stringResource(R.string.planner_step_free) else null,
    )
    Column(modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)) {
        Text(
            text = stringResource(R.string.planner_ends, origin, destination),
            modifier = Modifier.semantics { contentDescription = spokenEnds },
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = choices.joinToString(" · "),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Says if some modes are missing, or their data is old. */
@Composable
private fun DataWarnings(data: DataUiState, onDownload: () -> Unit) {
    if (data.missing.isEmpty() && !data.isStale) return
    val message = if (data.missing.isEmpty()) {
        stringResource(R.string.planner_stale)
    } else {
        val modes = data.missing.map { stringResource(it.nameRes) }
        stringResource(R.string.planner_missing, modes.joinToString())
    }
    WarningBanner(message, Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small)) {
        when (data.download) {
            RefreshState.RUNNING ->
                Text(stringResource(R.string.planner_downloading), style = MaterialTheme.typography.bodyMedium)

            RefreshState.WAITING ->
                Text(stringResource(KitR.string.kit_data_waiting), style = MaterialTheme.typography.bodyMedium)

            RefreshState.IDLE ->
                BannerButton(text = stringResource(R.string.planner_download), onClick = onDownload)
        }
    }
}

@ThemePreviews
@Composable
private fun JourneysPreview() = JourneysPreview(JourneysUiState.Found(previewItineraries()))

@ThemePreviews
@Composable
private fun NoJourneysPreview() = JourneysPreview(JourneysUiState.Found(emptyList()))

@ThemePreviews
@Composable
private fun NoTimetablesPreview() = JourneysPreview(JourneysUiState.NoTimetables)

@Composable
private fun JourneysPreview(state: JourneysUiState) {
    TransporteMadridTheme {
        Surface {
            JourneysContent(
                form = previewForm(),
                state = state,
                myPlace = MyPlace.NotNeeded,
                data = DataUiState(emptyList(), RefreshState.IDLE),
                actions = JourneysActions({}, {}, {}, {}),
            )
        }
    }
}
