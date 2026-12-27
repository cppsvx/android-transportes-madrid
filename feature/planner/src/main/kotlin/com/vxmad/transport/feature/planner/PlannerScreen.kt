package com.vxmad.transport.feature.planner

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.JourneyPreference
import com.vxmad.transport.core.designsystem.component.ChipFlow
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** Asks for the two ends of a journey, when it is, and what the user prefers. */
@Composable
fun PlannerScreen(
    onChoosePlace: (JourneyEnd) -> Unit,
    onSearch: () -> Unit,
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier,
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val accessibleModes by viewModel.accessibleModes.collectAsStateWithLifecycle()
    PlannerContent(
        form = form,
        accessibleModes = accessibleModes,
        actions = PlannerActions(
            onChoosePlace = onChoosePlace,
            onChooseTime = viewModel::choose,
            onChange = viewModel::change,
            onSearch = {
                // "Now" is not when the user looked for them before.
                viewModel.forgetJourneys()
                onSearch()
            },
        ),
        modifier = modifier,
    )
}

internal class PlannerActions(
    val onChoosePlace: (JourneyEnd) -> Unit,
    val onChooseTime: (TimeChoice) -> Unit,
    val onChange: (PlannerForm.() -> PlannerForm) -> Unit,
    val onSearch: () -> Unit,
)

/** Without [accessibleModes], there is no option to avoid the steps. */
@Composable
internal fun PlannerContent(
    form: PlannerForm,
    accessibleModes: List<TransportMode>,
    actions: PlannerActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            text = stringResource(R.string.planner_title),
            modifier = Modifier
                .padding(Spacing.medium)
                .semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Places(form, actions)
        SectionHeader(stringResource(R.string.planner_when))
        ChipFlow(
            labels = TimeChoice.entries.map { stringResource(it.labelRes) },
            selectedIndex = form.timeChoice.ordinal,
            onChipClick = { actions.onChooseTime(TimeChoice.entries[it]) },
        )
        val dateTime = form.dateTime
        if (form.timeChoice != TimeChoice.LEAVE_NOW && dateTime != null) {
            DateTimeButtons(
                dateTime = dateTime,
                onChangeDay = { day -> actions.onChange { with(day) } },
                onChangeTime = { time -> actions.onChange { with(time) } },
            )
        }
        SectionHeader(stringResource(R.string.planner_preference))
        ChipFlow(
            labels = JourneyPreference.entries.map { stringResource(it.labelRes) },
            selectedIndex = form.preference.ordinal,
            onChipClick = { actions.onChange { copy(preference = JourneyPreference.entries[it]) } },
        )
        // If the data that it needs is gone, whoever chose it can still take it off.
        if (accessibleModes.isNotEmpty() || form.isStepFree) {
            StepFreeOption(
                isChecked = form.isStepFree,
                modes = accessibleModes,
                onChange = { actions.onChange { copy(isStepFree = it) } },
            )
        }
        Button(
            onClick = actions.onSearch,
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.medium),
            enabled = form.isComplete,
        ) {
            Text(stringResource(R.string.planner_search))
        }
    }
}

@Composable
private fun Places(form: PlannerForm, actions: PlannerActions) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            PlaceRow(R.string.planner_from, form.origin, R.string.planner_choose_origin) {
                actions.onChoosePlace(JourneyEnd.ORIGIN)
            }
            PlaceRow(R.string.planner_to, form.destination, R.string.planner_choose_destination) {
                actions.onChoosePlace(JourneyEnd.DESTINATION)
            }
        }
        IconButton(
            onClick = { actions.onChange { swapped() } },
            modifier = Modifier.padding(end = Spacing.small),
        ) {
            Icon(painterResource(R.drawable.planner_ic_swap), stringResource(R.string.planner_swap))
        }
    }
    if (form.isSamePlace) {
        Text(
            text = stringResource(R.string.planner_same_place),
            modifier = Modifier.padding(horizontal = Spacing.medium),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun PlaceRow(@StringRes titleRes: Int, place: PlaceChoice?, @StringRes hintRes: Int, onClick: () -> Unit) {
    ListCell(
        title = stringResource(titleRes),
        subtitle = place?.let { placeName(it) } ?: stringResource(hintRes),
        onClick = onClick,
    )
}

@ThemePreviews
@Composable
private fun PlannerPreview() = PlannerPreview(previewForm())

@ThemePreviews
@Composable
private fun EmptyPlannerPreview() = PlannerPreview(PlannerForm())

@Composable
private fun PlannerPreview(form: PlannerForm) {
    TransporteMadridTheme {
        Surface { PlannerContent(form, listOf(TransportMode.METRO), PlannerActions({}, {}, {}, {})) }
    }
}
