package com.vxmad.transport.feature.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.unit.ColorProvider
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.departures.clockTime
import com.vxmad.transport.core.designsystem.theme.DarkModeColors
import com.vxmad.transport.core.designsystem.theme.LightModeColors
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.transit.kit.contentColourOn
import com.vxmad.transport.transit.kit.nameRes
import com.vxmad.transport.transit.kit.of
import com.vxmad.transport.transit.kit.shortNameRes
import com.vxmad.transport.transit.kit.R as KitR

private const val OPAQUE = 0xFF000000
private const val TIMES_IF_WIDE = 3
private const val TIMES = 2

/** The sign of a line, where it goes if there is room, and its next times. */
@Composable
internal fun DepartureLine(mode: TransportMode, line: WidgetLine, isWide: Boolean) {
    val context = LocalContext.current
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineSign(mode, line)
        Spacer(GlanceModifier.width(8.dp))
        if (isWide) {
            Text(
                text = line.destination ?: context.getString(KitR.string.kit_departure_unknown_destination),
                modifier = GlanceModifier.defaultWeight(),
                style = WidgetText.body,
                maxLines = 1,
            )
        }
        line.times.take(if (isWide) TIMES_IF_WIDE else TIMES).forEach { Time(it) }
    }
}

/** A cancelled one is struck through. */
@Composable
private fun Time(time: WidgetTime) {
    val text = clockTime(time.time, madridTimeZone).toString()
    val spoken = if (time.isCancelled) {
        LocalContext.current.getString(KitR.string.kit_departure_time_cancelled_spoken, text)
    } else {
        // The launcher uses the same views again after a refresh. Without this, one that is not cancelled
        // could keep the description of one that was.
        text
    }
    val style = WidgetText.time
    Text(
        text = text,
        modifier = GlanceModifier.padding(start = 6.dp).semantics { contentDescription = spoken },
        style = if (time.isCancelled) {
            style.copy(color = GlanceTheme.colors.error, textDecoration = TextDecoration.LineThrough)
        } else {
            style
        },
        maxLines = 1,
    )
}

/** As the sign of a line in the app: in the colour of the line or, without it, of the mode. */
@Composable
internal fun LineSign(mode: TransportMode, line: WidgetLine) {
    val context = LocalContext.current
    val name = line.name
    if (name == null) {
        ModeSign(mode)
        return
    }
    val lineRes = if (line.isNight) KitR.string.kit_line_night else KitR.string.kit_line
    val container = line.colour?.let { Color(OPAQUE or it.toLong()) }
    if (container == null) {
        ModeColouredSign(name, context.getString(lineRes, name), mode)
    } else {
        Sign(
            text = name,
            spoken = context.getString(lineRes, name),
            container = ColorProvider(container),
            content = ColorProvider(contentColourOn(container)),
            border = GlanceTheme.colors.outline,
        )
    }
}

@Composable
internal fun ModeSign(mode: TransportMode) {
    val context = LocalContext.current
    Row {
        ModeColouredSign(context.getString(mode.shortNameRes), context.getString(mode.nameRes), mode)
        Spacer(GlanceModifier.width(8.dp))
    }
}

@Composable
private fun ModeColouredSign(text: String, spoken: String, mode: TransportMode) {
    val light = LightModeColors.of(mode)
    val dark = DarkModeColors.of(mode)
    Sign(
        text = text,
        spoken = spoken,
        container = ColorProvider(day = light.container, night = dark.container),
        content = ColorProvider(day = light.content, night = dark.content),
        border = ColorProvider(day = light.border, night = dark.border),
    )
}

/** Glance draws no borders, so there is a box inside another. */
@Composable
private fun Sign(
    text: String,
    spoken: String,
    container: ColorProvider,
    content: ColorProvider,
    border: ColorProvider,
) {
    Box(
        modifier = GlanceModifier
            .background(border)
            .cornerRadius(4.dp)
            .padding(1.dp)
            .semantics { contentDescription = spoken },
    ) {
        Text(
            text = text,
            modifier = GlanceModifier
                .background(container)
                .cornerRadius(3.dp)
                .padding(horizontal = 6.dp, vertical = 1.dp),
            style = WidgetText.sign.copy(color = content),
            maxLines = 1,
        )
    }
}
