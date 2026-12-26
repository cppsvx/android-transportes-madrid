package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.lines.lineNameOrder
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import com.vxmad.transport.core.designsystem.theme.ModeSurface
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

private const val OPAQUE = 0xFF000000

/** Above it, black contrasts more than white. */
private const val LIGHT_LUMINANCE = 0.179f

/** What people call the line. */
internal val Route.displayName: String get() = shortName ?: longName ?: id

/**
 * Renfe publishes some lines as several routes with the same short name. The long name of each one is
 * only one of its ways, so the line has none. They come in no order that people know, unlike those
 * of the other operators.
 */
internal fun List<Route>.eachLineOnce(): List<Route> {
    val lines = groupBy { it.displayName }.values.map { routes ->
        routes.first().copy(longName = routes.map { it.longName }.distinct().singleOrNull())
    }
    val (cercanias, others) = lines.partition { it.mode == TransportMode.CERCANIAS }
    return cercanias.sortedWith(compareBy(lineNameOrder) { it.displayName }) + others
}

/** The sign of a line, in its colour. TalkBack reads "Line C1". */
@Composable
internal fun RouteBadge(route: Route, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.kit_line, route.displayName)
    ModeSurface(route.accent, modifier = modifier.clearAndSetSemantics { contentDescription = description }) {
        Text(
            text = route.displayName,
            modifier = Modifier
                .widthIn(min = 40.dp, max = 120.dp)
                .padding(Spacing.extraSmall),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The border shows the shape of the badge if its colour is like the background. */
internal val Route.accent: ModeAccent
    @Composable get() = colour?.let {
        val container = Color(OPAQUE or it.toLong())
        ModeAccent(container, contentColourOn(container), border = MaterialTheme.colorScheme.outline)
    } ?: mode.accent

/** The text colour of the operator is not used: some, such as white on the yellow of C5, cannot be read. */
internal fun contentColourOn(container: Color): Color =
    if (container.luminance() > LIGHT_LUMINANCE) Color.Black else Color.White

@ThemePreviews
@Composable
private fun RouteBadgePreview() {
    val colours = listOf("C1" to 0x75B6E0, "C5" to 0xFECB00, "C7" to 0xDE0118, "27" to 0x0178BC, "551" to null)
    TransporteMadridTheme {
        Surface {
            Column(
                modifier = Modifier.padding(Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                colours.forEach { (name, colour) -> RouteBadge(previewRoute(name, colour)) }
            }
        }
    }
}

/** For previews and tests. */
internal fun previewRoute(name: String, colour: Int?, mode: TransportMode = TransportMode.CERCANIAS) =
    Route(mode, id = name, shortName = name, longName = null, colour = colour, textColour = null)
