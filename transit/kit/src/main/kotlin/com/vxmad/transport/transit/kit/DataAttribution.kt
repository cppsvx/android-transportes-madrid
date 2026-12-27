package com.vxmad.transport.transit.kit

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/** What the licence of a source asks to show. The conditions are in docs/DATA_SOURCES.md. */
private enum class Source(@param:StringRes val textRes: Int, val url: String) {
    RENFE(R.string.kit_attribution_renfe, "https://data.renfe.com"),
    EMT(R.string.kit_attribution_emt, "https://www.emtmadrid.es"),
    CRTM(R.string.kit_attribution_crtm, "https://www.crtm.es"),
}

private val TransportMode.source: Source
    get() = when (this) {
        TransportMode.CERCANIAS -> Source.RENFE
        TransportMode.EMT_BUS -> Source.EMT
        TransportMode.METRO, TransportMode.INTERURBAN_BUS -> Source.CRTM
    }

/** For where [DataAttribution] cannot be used, such as a widget. */
@get:StringRes
val TransportMode.attributionRes: Int get() = source.textRes

/** Credits the operators of [modes]. Every screen with their data must have it. */
@Composable
fun DataAttribution(modes: Collection<TransportMode>, modifier: Modifier = Modifier) {
    AttributionLinks(
        links = modes.map { it.source }.distinct().map { stringResource(it.textRes) to it.url },
        modifier = modifier,
    )
}

/** The credits of sources that are not of a mode: what they ask to show, and their address. */
@Composable
fun AttributionLinks(links: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val linkStyles = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    // On a wide screen they share a line, to leave more room for the rest.
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
    ) {
        links.forEach { (text, url) ->
            Text(
                text = buildAnnotatedString {
                    withLink(LinkAnnotation.Url(url, linkStyles)) { append(text) }
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DataAttributionPreview() {
    TransporteMadridTheme {
        Surface { DataAttribution(TransportMode.entries) }
    }
}
