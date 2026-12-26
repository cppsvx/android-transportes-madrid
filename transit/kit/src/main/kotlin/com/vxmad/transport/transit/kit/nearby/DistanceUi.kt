package com.vxmad.transport.transit.kit.nearby

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.transit.kit.R
import kotlin.math.roundToInt

private const val METRES_IN_KILOMETRE = 1000

/** The location is not more precise than this. */
private const val STEP_METRES = 10

/** Such as "120 m" or "1.2 km". */
@Composable
internal fun distanceText(metres: Double): String {
    val rounded = (metres / STEP_METRES).roundToInt() * STEP_METRES
    return if (rounded < METRES_IN_KILOMETRE) {
        stringResource(R.string.kit_distance_metres, rounded)
    } else {
        stringResource(R.string.kit_distance_kilometres, metres / METRES_IN_KILOMETRE)
    }
}
