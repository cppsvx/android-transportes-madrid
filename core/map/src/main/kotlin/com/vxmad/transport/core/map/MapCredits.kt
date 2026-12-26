package com.vxmad.transport.core.map

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** In the order, and with the words, that OpenFreeMap asks for. */
private enum class Credit(@param:StringRes val textRes: Int, val url: String) {
    OPEN_FREE_MAP(R.string.map_credit_openfreemap, "https://openfreemap.org"),
    OPEN_MAP_TILES(R.string.map_credit_openmaptiles, "https://www.openmaptiles.org"),
    OPEN_STREET_MAP(R.string.map_credit_openstreetmap, "https://www.openstreetmap.org/copyright"),
}

/** Who makes the background map. Their licences ask for it to be always visible, not behind a button. */
@Composable
internal fun MapCredits(modifier: Modifier = Modifier) {
    val linkStyles = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    val credits = Credit.entries.map { it to stringResource(it.textRes) }
    Surface(modifier = modifier, shape = MaterialTheme.shapes.extraSmall) {
        Text(
            text = buildAnnotatedString {
                credits.forEachIndexed { index, (credit, text) ->
                    if (index > 0) append(" ")
                    withLink(LinkAnnotation.Url(credit.url, linkStyles)) { append(text) }
                }
            },
            modifier = Modifier.padding(horizontal = Spacing.small, vertical = Spacing.extraSmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@ThemePreviews
@Composable
private fun MapCreditsPreview() {
    TransporteMadridTheme { MapCredits() }
}
