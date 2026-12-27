package com.vxmad.transport.feature.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.departures.clockTime
import com.vxmad.transport.core.feeds.madridTimeZone
import com.vxmad.transport.feature.widgets.refresh.RefreshAction
import com.vxmad.transport.transit.kit.attributionRes
import com.vxmad.transport.transit.kit.departures.departuresPeriod
import com.vxmad.transport.transit.kit.nameRes
import kotlin.time.Instant
import com.vxmad.transport.transit.kit.R as KitR

private val wideWidth = 250.dp

/** From here on there is room for the name of the stop, a line and the source of the data. */
private val creditHeight = 64.dp
private val tallHeight = 150.dp

/** 2×1, 4×1 and 4×2 cells. The first one is for launchers with very low cells, and the last one with high ones. */
internal val widgetSizes = setOf(
    DpSize(110.dp, 40.dp),
    DpSize(110.dp, creditHeight),
    DpSize(wideWidth, creditHeight),
    DpSize(wideWidth, tallHeight),
    DpSize(wideWidth, 230.dp),
)

/** The row of the refresh button and the padding, that do not grow with the text. */
private val fixedHeight = 56.dp
private val footerHeight = 28.dp
private val lineHeight = 22.dp

/** How many lines a tall widget has room for. The user can make the text of the phone bigger. */
private fun linesThatFit(height: Dp, fontScale: Float): Int =
    ((height - fixedHeight - footerHeight * fontScale) / (lineHeight * fontScale)).toInt().coerceAtLeast(1)

/**
 * A widget of any size. The times are those of the clock and not the minutes that are left, because it
 * is drawn again only every some minutes.
 *
 * [content] is null until it is loaded. [onClick] opens the stop or, if the widget has none, the search.
 */
@Composable
internal fun StopWidgetLayout(
    mode: TransportMode,
    hasStop: Boolean,
    content: WidgetContent?,
    now: Instant,
    onClick: Action,
) {
    val size = LocalSize.current
    val isWide = size.width >= wideWidth
    val isTall = size.height >= tallHeight
    val context = LocalContext.current
    val maxLines = if (isTall) linesThatFit(size.height, context.resources.configuration.fontScale) else 1
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .clickable(onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (isWide) ModeSign(mode)
                Text(
                    text = content?.stopName ?: context.getString(mode.nameRes),
                    modifier = GlanceModifier.defaultWeight(),
                    style = WidgetText.title,
                    maxLines = 1,
                )
                if (isTall && hasStop) RefreshButton()
            }
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    if (hasStop) {
                        WidgetBody(mode, content, now, isWide, maxLines)
                    } else {
                        Message(context.getString(R.string.widgets_no_stop), maxLines = 2)
                    }
                }
                if (isWide && !isTall && hasStop) RefreshButton()
            }
            if (size.height >= creditHeight) Footer(mode, content, hasStatus = isWide)
        }
    }
}

/** The departures, or why there are none. */
@Composable
private fun WidgetBody(mode: TransportMode, content: WidgetContent?, now: Instant, isWide: Boolean, maxLines: Int) {
    val context = LocalContext.current
    val lines = content?.linesFrom(now).orEmpty()
    val messageLines = if (LocalSize.current.height >= creditHeight) 2 else 1
    when {
        content?.source == WidgetSource.UNPUBLISHED -> LinesWithoutTimes(mode, content.lines, isWide)
        lines.isEmpty() -> Message(emptyMessage(context, content), messageLines)
        else -> lines.take(maxLines).forEach { DepartureLine(mode, it, isWide) }
    }
}

private fun emptyMessage(context: Context, content: WidgetContent?): String = when {
    content == null -> context.getString(R.string.widgets_loading)

    content.source == WidgetSource.NOT_DOWNLOADED -> context.getString(KitR.string.kit_favourite_no_timetable)

    content.source == WidgetSource.STOP_NOT_FOUND -> context.getString(KitR.string.kit_stop_not_found)

    // There were some when they were read, so it is not true that nothing leaves.
    content.lines.isNotEmpty() -> context.getString(R.string.widgets_outdated)

    else -> {
        val hours = departuresPeriod.inWholeHours.toInt()
        context.resources.getQuantityString(KitR.plurals.kit_departures_none, hours, hours)
    }
}

@Composable
private fun Message(text: String, maxLines: Int) {
    Text(text = text, style = WidgetText.body, maxLines = maxLines)
}

/** Where the times come from and from when they are, if [hasStatus], and who gives the data. */
@Composable
private fun Footer(mode: TransportMode, content: WidgetContent?, hasStatus: Boolean) {
    val context = LocalContext.current
    val status = if (hasStatus) content?.let { statusOf(context, mode, it) } else null
    if (status != null) Text(text = status, style = WidgetText.small, maxLines = 1)
    Text(text = context.getString(mode.attributionRes), style = WidgetText.small, maxLines = 1)
}

/** Real time always says its hour, because it can be some minutes old. */
private fun statusOf(context: Context, mode: TransportMode, content: WidgetContent): String? {
    val time = clockTime(content.updatedAt, madridTimeZone)
    return when (content.source) {
        WidgetSource.REAL_TIME -> context.getString(KitR.string.kit_live_updated, time)

        WidgetSource.STALE_TIMETABLE -> context.getString(KitR.string.kit_timetable_stale)

        WidgetSource.TIMETABLE -> if (mode == TransportMode.INTERURBAN_BUS) {
            context.getString(KitR.string.kit_timetable_unconfirmed)
        } else {
            context.getString(R.string.widgets_timetable, time)
        }

        WidgetSource.NOT_DOWNLOADED, WidgetSource.STOP_NOT_FOUND, WidgetSource.UNPUBLISHED -> null
    }
}

@Composable
private fun RefreshButton() {
    Box(
        modifier = GlanceModifier.size(48.dp).clickable(actionRunCallback<RefreshAction>()),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(KitR.drawable.kit_ic_refresh),
            contentDescription = LocalContext.current.getString(R.string.widgets_refresh),
            modifier = GlanceModifier.size(20.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
        )
    }
}

/** The lines of a stop whose operator publishes no timetable. */
@Composable
private fun LinesWithoutTimes(mode: TransportMode, lines: List<WidgetLine>, isWide: Boolean) {
    Row(modifier = GlanceModifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        lines.take(if (isWide) MAX_SIGNS_IF_WIDE else MAX_SIGNS).forEach {
            LineSign(mode, it)
            Spacer(GlanceModifier.width(4.dp))
        }
    }
    if (isWide) Message(LocalContext.current.getString(KitR.string.kit_timetable_unpublished_short), maxLines = 1)
}

/** Glance allows ten elements in a row, and each sign has a space after it. */
private const val MAX_SIGNS_IF_WIDE = 5
private const val MAX_SIGNS = 3
