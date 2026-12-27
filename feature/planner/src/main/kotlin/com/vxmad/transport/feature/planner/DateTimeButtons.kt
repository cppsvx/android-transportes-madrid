package com.vxmad.transport.feature.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.formatDay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

private const val MILLIS_PER_DAY = 86_400_000L

/** The day and the time of the journey. Each one opens a dialog that changes it. */
@Composable
internal fun DateTimeButtons(
    dateTime: LocalDateTime,
    onChangeDay: (LocalDate) -> Unit,
    onChangeTime: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isChoosingDay by rememberSaveable { mutableStateOf(false) }
    var isChoosingTime by rememberSaveable { mutableStateOf(false) }
    val day = formatDay(dateTime.date)
    val time = dateTime.time.toString()
    val spokenDay = stringResource(R.string.planner_change_day, day)
    val spokenTime = stringResource(R.string.planner_change_time, time)
    FlowRow(
        modifier = modifier.padding(horizontal = Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        OutlinedButton(onClick = { isChoosingDay = true }) {
            Text(day, Modifier.semantics { contentDescription = spokenDay })
        }
        OutlinedButton(onClick = { isChoosingTime = true }) {
            Text(time, Modifier.semantics { contentDescription = spokenTime })
        }
    }
    if (isChoosingDay) DayDialog(dateTime.date, onChangeDay, onDismiss = { isChoosingDay = false })
    if (isChoosingTime) TimeDialog(dateTime.time, onChangeTime, onDismiss = { isChoosingTime = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(day: LocalDate, onChange: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // It counts the days in UTC, whatever the time zone of the phone is.
    val state = rememberDatePickerState(initialSelectedDateMillis = day.toEpochDays() * MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            AcceptButton {
                state.selectedDateMillis?.let { onChange(LocalDate.fromEpochDays(it / MILLIS_PER_DAY)) }
                onDismiss()
            }
        },
        dismissButton = { CancelButton(onDismiss) },
    ) {
        DatePicker(state)
    }
}

/** It has fields, and not a clock, which does not fit with a large text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(time: LocalTime, onChange: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            AcceptButton {
                onChange(LocalTime(state.hour, state.minute))
                onDismiss()
            }
        },
        dismissButton = { CancelButton(onDismiss) },
        text = { TimeInput(state) },
    )
}

@Composable
private fun AcceptButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(R.string.planner_accept)) }
}

@Composable
private fun CancelButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(R.string.planner_cancel)) }
}
