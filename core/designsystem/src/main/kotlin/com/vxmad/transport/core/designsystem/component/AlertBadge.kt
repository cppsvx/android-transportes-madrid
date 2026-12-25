package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.vxmad.transport.core.designsystem.R
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** The number of service alerts of a line or stop. TalkBack reads it as "3 alerts". */
@Composable
fun AlertBadge(count: Int, modifier: Modifier = Modifier) {
    val description = pluralStringResource(R.plurals.designsystem_alerts, count, count)
    Badge(modifier = modifier.clearAndSetSemantics { contentDescription = description }) {
        Text(text = count.toString())
    }
}

@ThemePreviews
@Composable
private fun AlertBadgePreview() {
    TransporteMadridTheme {
        Surface {
            AlertBadge(count = 3, modifier = Modifier.padding(Spacing.medium))
        }
    }
}
