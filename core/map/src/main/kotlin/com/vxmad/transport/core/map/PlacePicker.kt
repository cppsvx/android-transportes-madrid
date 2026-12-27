package com.vxmad.transport.core.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.designsystem.theme.Spacing
import org.maplibre.android.maps.MapLibreMap

private val crossSize = 40.dp
private val crossWidth = 3.dp
private val outlineWidth = 7.dp

/** Marks the centre of the map, which is the place that [ChoosePlaceButton] gives. */
@Composable
internal fun CentreCross(modifier: Modifier = Modifier) {
    val colour = MaterialTheme.colorScheme.onSurface
    // Without it, the cross is lost over the dark circles of the stops.
    val outline = MaterialTheme.colorScheme.surface
    Canvas(modifier.size(crossSize)) {
        drawCross(outline, outlineWidth)
        drawCross(colour, crossWidth)
    }
}

private fun DrawScope.drawCross(colour: Color, width: Dp) {
    // The round ends of the outline need room too.
    val margin = outlineWidth.toPx() / 2
    val ends = listOf(
        Offset(center.x, margin) to Offset(center.x, size.height - margin),
        Offset(margin, center.y) to Offset(size.width - margin, center.y),
    )
    ends.forEach { (start, end) -> drawLine(colour, start, end, width.toPx(), StrokeCap.Round) }
}

/** Without a [label], it offers the stops near the cross. */
@Composable
internal fun ChoosePlaceButton(
    map: MapLibreMap?,
    label: String?,
    onChoose: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = { map?.cameraPosition?.target?.let { onChoose(GeoPoint(it.latitude, it.longitude)) } },
        modifier = modifier.padding(top = Spacing.small),
        enabled = map != null,
    ) {
        Text(label ?: stringResource(R.string.map_choose_place))
    }
}
