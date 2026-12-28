package com.vxmad.transport.transit.kit.search

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.R

/** How many stops there are. TalkBack says it while the user types: without it, they do not know that there are. */
@Composable
internal fun ResultCount(count: Int, modifier: Modifier = Modifier) {
    Text(
        text = pluralStringResource(R.plurals.kit_search_count, count, count),
        modifier = modifier
            .padding(horizontal = Spacing.medium)
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
