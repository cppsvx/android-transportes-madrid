package com.vxmad.transport.transit.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.CercaniasArea
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.area
import com.vxmad.transport.core.common.areaCode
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
val Route.displayName: String get() = shortName ?: longName ?: id

/** The same in every route of a line. The C1 of Madrid and that of Málaga are two lines. */
internal val Route.lineKey: Pair<String?, String> get() = ref.areaCode to displayName

/**
 * Renfe publishes some lines as several routes with the same short name. The long name of each one is
 * only one of its ways, so the line has none.
 *
 * The lines of [modesWithoutOrder] go by their area and their number, and the others in the order of the operator.
 */
internal fun List<Route>.eachLineOnce(): List<Route> {
    val lines = groupBy { it.lineKey }.values.map { routes ->
        routes.first().copy(longName = routes.map { it.longName }.distinct().singleOrNull())
    }
    val (unordered, ordered) = lines.partition { it.mode in modesWithoutOrder }
    val byArea = compareBy<Route, CercaniasArea?>(nullsLast()) { it.ref.area }
    return unordered.sortedWith(byArea.thenBy(lineNameOrder) { it.displayName }) + ordered
}

/** Their feeds have the lines in no order that people know. That of CRTM has them by bus company. */
private val modesWithoutOrder = setOf(TransportMode.CERCANIAS, TransportMode.INTERURBAN_BUS)

/** The sign of a line, in its colour, with a moon if it runs only at night. TalkBack reads "Line C1". */
@Composable
fun RouteBadge(route: Route, modifier: Modifier = Modifier) {
    val description = route.spokenName
    ModeSurface(route.accent, modifier = modifier.clearAndSetSemantics { contentDescription = description }) {
        Row(
            modifier = Modifier
                .widthIn(min = 40.dp, max = 120.dp)
                .padding(Spacing.extraSmall),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (route.isNight) {
                Icon(painterResource(R.drawable.kit_ic_night), contentDescription = null, Modifier.size(12.dp))
            }
            Text(
                text = route.displayName,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Such as "Line C1". */
internal val Route.spokenName: String
    @Composable get() = stringResource(if (isNight) R.string.kit_line_night else R.string.kit_line, displayName)

/** The border shows the shape of the badge if its colour is like the background. */
internal val Route.accent: ModeAccent
    @Composable get() {
        val outline = MaterialTheme.colorScheme.outline
        val ofLine = colour?.let {
            val container = Color(OPAQUE or it.toLong())
            ModeAccent(container, contentColourOn(container), border = outline)
        }
        val ofMetro = if (mode == TransportMode.METRO) metroLineAccent(displayName, outline) else null
        return ofLine ?: ofMetro ?: mode.accent
    }

/** The text colour of the operator is not used: some, such as white on the yellow of C5, cannot be read. */
fun contentColourOn(container: Color): Color =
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
                RouteBadge(previewRoute("N1", colour = 0x000000).copy(isNight = true))
            }
        }
    }
}

/** For previews and tests. */
fun previewRoute(name: String, colour: Int?, mode: TransportMode = TransportMode.CERCANIAS) =
    Route(mode, id = name, shortName = name, longName = null, colour = colour, textColour = null)
