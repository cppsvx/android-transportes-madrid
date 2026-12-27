package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.designsystem.theme.Spacing

/** Opens the fares from a stop or a line. The screen of the fares is in another module. */
@Composable
internal fun FaresButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier.padding(horizontal = Spacing.small)) {
        Text(text = stringResource(R.string.kit_fares))
    }
}
