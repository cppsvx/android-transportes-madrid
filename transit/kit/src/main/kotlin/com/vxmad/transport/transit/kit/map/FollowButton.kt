package com.vxmad.transport.transit.kit.map

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.transit.kit.R

private val progressSize = 24.dp

/** Takes the map to where the user is, and makes it follow them. While it does, the button is filled. */
@Composable
internal fun FollowButton(
    isFollowing: Boolean,
    isSearching: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colours = MaterialTheme.colorScheme
    val description = stringResource(if (isSearching) R.string.kit_location_searching else R.string.kit_map_follow)
    SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier.semantics {
            contentDescription = description
            selected = isFollowing
        },
        containerColor = if (isFollowing) colours.primary else colours.surface,
        contentColor = if (isFollowing) colours.onPrimary else colours.onSurface,
    ) {
        if (isSearching) {
            // The button already says it.
            CircularProgressIndicator(Modifier.size(progressSize).clearAndSetSemantics {})
        } else {
            Icon(painterResource(R.drawable.kit_ic_my_location), contentDescription = null)
        }
    }
}

@ThemePreviews
@Composable
private fun FollowButtonPreview() {
    TransporteMadridTheme {
        Row {
            FollowButton(isFollowing = false, isSearching = false, onClick = {})
            FollowButton(isFollowing = false, isSearching = true, onClick = {})
            FollowButton(isFollowing = true, isSearching = false, onClick = {})
        }
    }
}
