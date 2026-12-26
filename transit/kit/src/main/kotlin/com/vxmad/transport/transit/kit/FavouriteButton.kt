package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** The star of [name]. TalkBack also says if it is on. */
@Composable
internal fun FavouriteButton(
    name: String,
    isFavourite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconToggleButton(checked = isFavourite, onCheckedChange = { onToggle() }, modifier = modifier) {
        Icon(
            painter = painterResource(if (isFavourite) R.drawable.kit_ic_star else R.drawable.kit_ic_star_outline),
            contentDescription = stringResource(R.string.kit_favourite, name),
        )
    }
}

@ThemePreviews
@Composable
private fun FavouriteButtonPreview() {
    TransporteMadridTheme {
        Surface {
            Row {
                FavouriteButton(name = "Sol", isFavourite = false, onToggle = {})
                FavouriteButton(name = "Sol", isFavourite = true, onToggle = {})
            }
        }
    }
}
