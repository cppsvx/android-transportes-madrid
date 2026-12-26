package com.vxmad.transport.transit.kit

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlin.time.Instant

/** When something was updated, as the phone writes dates and in its time zone. */
@Composable
fun formatDateAndTime(time: Instant): String = DateUtils.formatDateTime(
    LocalContext.current,
    time.toEpochMilliseconds(),
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
)
